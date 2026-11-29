package com.wwaypoints.client.sharing;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Makes sure the backend hears that the player left a place.
 *
 * The account socket outlives worlds, so closing it no longer says so: a departure
 * the backend refuses or never receives leaves the player listed. It is retried with
 * bounded backoff until it is heard, another player signs in, or a report supersedes it.
 * No retry is sent once a report for the same place has been.
 */
final class SharingPresenceWithdrawal {
	static final int MAX_ATTEMPTS = 8;
	private static final int MAX_PLACES = 4;
	/** Requests in flight at once, which also bounds what is remembered about superseded ones. */
	private static final int MAX_IN_FLIGHT = 8;
	/** Longer than the transport's own timeouts; only a request that never completes reaches it. */
	private static final long GIVE_UP_MS = 30_000L;
	private static final long BASE_DELAY_MS = 2_000L;
	private static final long MAX_DELAY_MS = 60_000L;

	interface Request {
		CompletableFuture<Void> send(String token, SharingWorldContext context);
	}

	private static final class Departure {
		String token;
		/** Whose departure it is; a new session of the same player carries on with it. */
		final String account;
		final SharingWorldContext place;
		/** The token was refused, so only a new session of the same player can succeed. */
		boolean expired;
		int attempts;
		long retryAt;
		/** Non-null while a request for it is in flight. Completes normally however that ends. */
		CompletableFuture<Void> inFlight;
		long sentAt;

		Departure(String token, String account, SharingWorldContext place) {
			this.token = token;
			this.account = account;
			this.place = place;
		}
	}

	private final Request request;
	private final LongSupplier clock;
	private final DoubleSupplier jitter;
	private final List<Departure> departures = new ArrayList<>();
	/** Superseded, evicted or dropped departures whose request is still in flight; they are never retried. */
	private final List<Departure> settling = new ArrayList<>();
	private long epoch;

	SharingPresenceWithdrawal(Request request, LongSupplier clock, DoubleSupplier jitter) {
		this.request = request;
		this.clock = clock;
		this.jitter = jitter;
	}

	void leave(String token, String account, SharingWorldContext place) {
		Departure departure = new Departure(token, account, place);
		synchronized (this) {
			epoch++;
			supersede(old -> samePlace(old.place, place));
			if (departures.size() >= MAX_PLACES) {
				Departure oldest = departures.get(0);
				supersede(old -> old == oldest);
			}
			departures.add(departure);
			// Otherwise tick() sends it once there is room.
			if (!begin(departure)) return;
		}
		attempt(departure);
	}

	/** Runs on the game thread, in worlds and menus alike. */
	void tick(String token, String account) {
		List<Runnable> abandoned = new ArrayList<>();
		long now = clock.getAsLong();
		synchronized (this) {
			for (List<Departure> sent : List.of(departures, settling)) for (Departure departure : sent) {
				CompletableFuture<Void> attempt = departure.inFlight;
				if (attempt != null && now - departure.sentAt >= GIVE_UP_MS)
					abandoned.add(() -> finished(departure, attempt, new java.util.concurrent.TimeoutException()));
			}
		}
		abandoned.forEach(Runnable::run);
		List<Departure> due = new ArrayList<>();
		synchronized (this) {
			// Signed out, or signed in as nobody known yet: the retries wait to learn whose session comes next.
			supersede(departure -> !departure.token.equals(token)
				&& !account.isBlank() && !departure.account.equals(account));
			for (Departure departure : departures) {
				if (departure.inFlight != null || token.isBlank()) continue;
				if (!departure.token.equals(token)) {
					if (account.isBlank()) continue;
					departure.token = token;
					departure.expired = false;
				}
				if (!departure.expired && now >= departure.retryAt && begin(departure)) due.add(departure);
			}
		}
		due.forEach(this::attempt);
	}

	/**
	 * Sends a presence report in order with the departures. One for the same place drops
	 * its retry before the report goes out and waits for a request already in flight; one
	 * for another place ends the retries only when acknowledged, because until then the
	 * backend still has the player where they were.
	 */
	CompletableFuture<Boolean> report(String token, SharingWorldContext place, Supplier<CompletableFuture<Boolean>> send) {
		long sentIn;
		CompletableFuture<Void> wait = null;
		synchronized (this) {
			sentIn = epoch;
			supersede(old -> samePlace(old.place, place));
			for (Departure departure : settling) {
				if (!guards(departure.place, place)) continue;
				wait = wait == null ? departure.inFlight : CompletableFuture.allOf(wait, departure.inFlight);
			}
		}
		CompletableFuture<Boolean> result = wait == null ? send.get() : wait.thenCompose(ignored -> {
			synchronized (this) {
				if (epoch != sentIn)
					return CompletableFuture.failedFuture(new IllegalStateException("Sharing context changed."));
			}
			return send.get();
		});
		return result.whenComplete((online, error) -> {
			if (error != null || !Boolean.TRUE.equals(online)) return;
			synchronized (this) {
				// A report sent before the player left says nothing about the departure.
				if (epoch == sentIn) supersede(old -> true);
			}
		});
	}

	private boolean begin(Departure departure) {
		long inFlight = settling.size() + departures.stream().filter(other -> other.inFlight != null).count();
		if (inFlight >= MAX_IN_FLIGHT) return false;
		departure.inFlight = new CompletableFuture<>();
		departure.sentAt = clock.getAsLong();
		return true;
	}

	private void attempt(Departure departure) {
		CompletableFuture<Void> attempt;
		synchronized (this) { attempt = departure.inFlight; }
		CompletableFuture<Void> answer;
		try {
			answer = request.send(departure.token, departure.place);
		} catch (RuntimeException error) {
			answer = CompletableFuture.failedFuture(error);
		}
		answer.whenComplete((ignored, error) -> finished(departure, attempt, error));
	}

	private void finished(Departure departure, CompletableFuture<Void> attempt, Throwable error) {
		synchronized (this) {
			// The late answer of an attempt already given up.
			if (attempt == null || departure.inFlight != attempt) return;
			departure.inFlight = null;
			settling.remove(departure);
			departure.attempts++;
			departure.expired = expired(error) && !departure.account.isBlank();
			if (error == null || !retryable(error) && !departure.expired || departure.attempts >= MAX_ATTEMPTS) {
				departures.remove(departure);
			} else {
				long delay = Math.min(MAX_DELAY_MS, BASE_DELAY_MS << (departure.attempts - 1));
				delay = Math.max(delay, SharingRetryBackoff.retryAfterMillis(error));
				// Lengthened only, so a served Retry-After stays a floor.
				delay += (long) (Math.max(0, Math.min(1, jitter.getAsDouble())) * Math.min(MAX_DELAY_MS, delay) / 2);
				departure.retryAt = clock.getAsLong() + delay;
			}
		}
		// Outside the lock: a report waiting on this is sent by its completion.
		attempt.complete(null);
	}

	private void supersede(java.util.function.Predicate<Departure> which) {
		departures.removeIf(departure -> {
			if (!which.test(departure)) return false;
			if (departure.inFlight != null) settling.add(departure);
			return true;
		});
	}

	private static boolean retryable(Throwable error) {
		while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
		if (!(error instanceof SharingApiClient.SharingApiException api)) return true;
		return SharingRetryBackoff.isThrottled(api) || api.statusCode() >= 500;
	}

	private static boolean expired(Throwable error) {
		while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
		return error instanceof SharingApiClient.SharingApiException api && api.statusCode() == 401;
	}

	private static boolean samePlace(SharingWorldContext a, SharingWorldContext b) {
		return guards(a, b) || a.serverKey().equals(b.serverKey()) && a.worldKey().equals(b.worldKey());
	}

	/** The backend's own guard: a disconnect removes only an entry at its server and instance. */
	private static boolean guards(SharingWorldContext departure, SharingWorldContext report) {
		return departure.serverKey().equals(report.serverKey()) && departure.instanceKey().equals(report.instanceKey());
	}
}
