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
	/** How long a join gives the next place to report itself, which makes the departure unnecessary. */
	private static final long JOIN_GRACE_MS = 2_000L;
	/** How long a report can delay withdrawal from a different place on a guarded backend. */
	private static final long REPORT_GRACE_MS = 3_000L;
	/** How long a report for another place holds back for a departure. */
	private static final long YIELD_MS = 3_000L;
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
		/** Completes with it, or after YIELD_MS: how long a report for another place holds back. */
		CompletableFuture<Void> yielded;
		long sentAt;

		Departure(String token, String account, SharingWorldContext place) {
			this.token = token;
			this.account = account;
			this.place = place;
		}
	}

	/** A report sent: in flight, and perhaps where the backend now has the player. Compared by identity. */
	private static final class Held {
		final String token;
		final SharingWorldContext place;
		final long sentAt;

		Held(String token, SharingWorldContext place, long sentAt) {
			this.token = token;
			this.place = place;
			this.sentAt = sentAt;
		}
	}

	private final Request request;
	private final LongSupplier clock;
	private final DoubleSupplier jitter;
	private final List<Departure> departures = new ArrayList<>();
	/** Superseded, evicted or dropped departures whose request is still in flight; they are never retried. */
	private final List<Departure> settling = new ArrayList<>();
	private final List<Held> reports = new ArrayList<>();
	/** The last place acknowledged, then those reported since. */
	private final List<Held> held = new ArrayList<>();
	private long epoch;

	SharingPresenceWithdrawal(Request request, LongSupplier clock, DoubleSupplier jitter) {
		this.request = request;
		this.clock = clock;
		this.jitter = jitter;
	}

	/**
	 * The player left {@code place}, or null when that is unknown. Any other place a report
	 * was sent for since the last acknowledgement may be the one the backend still holds,
	 * and it ignores a departure from anywhere else, so those are left too.
	 */
	void leave(String token, String account, SharingWorldContext place) { leave(token, account, place, 0L); }

	/**
	 * Leaves what is still held at a join that no disconnect came before, unless the next
	 * place is reported first. That report replaces the old place on arrival, while a
	 * departure would take the player off the backend until it did.
	 */
	void leaveUnlessReplaced(String token, String account, SharingWorldContext place) {
		leave(token, account, place, JOIN_GRACE_MS);
	}

	private void leave(String token, String account, SharingWorldContext place, long graceMs) {
		synchronized (this) {
			epoch++;
			List<SharingWorldContext> places = new ArrayList<>();
			for (Held other : held) {
				if (other.token.equals(token) && (place == null || !guards(other.place, place))) places.add(other.place);
			}
			held.clear();
			if (place != null) places.add(place);
			for (SharingWorldContext left : places) {
				supersede(old -> guards(old.place, left));
				if (departures.size() >= MAX_PLACES) {
					Departure oldest = departures.get(0);
					supersede(old -> old == oldest);
				}
				Departure departure = new Departure(token, account, left);
				departure.retryAt = clock.getAsLong() + graceMs;
				departures.add(departure);
			}
		}
		pump(departure -> departure.attempts == 0, false);
	}

	/** Whether the backend may hold a place for this session that has not been left. */
	synchronized boolean holds(String token) {
		return held.stream().anyMatch(place -> place.token.equals(token));
	}

	/** Runs on the game thread, in worlds and menus alike. */
	void tick(String token, String account, boolean disconnectWithdraws) {
		List<Runnable> due = new ArrayList<>();
		long now = clock.getAsLong();
		synchronized (this) {
			reports.removeIf(report -> now - report.sentAt >= GIVE_UP_MS);
			for (List<Departure> sent : List.of(departures, settling)) for (Departure departure : sent) {
				CompletableFuture<Void> attempt = departure.inFlight;
				if (attempt == null) continue;
				CompletableFuture<Void> yielded = departure.yielded;
				if (now - departure.sentAt >= YIELD_MS) due.add(() -> yielded.complete(null));
				if (now - departure.sentAt >= GIVE_UP_MS)
					due.add(() -> finished(departure, attempt, new java.util.concurrent.TimeoutException()));
			}
			// Signed out, or signed in as nobody known yet: the retries wait to learn whose session comes next.
			supersede(departure -> !departure.token.equals(token)
				&& !account.isBlank() && !departure.account.equals(account));
			for (Departure departure : departures) {
				if (departure.token.equals(token) || departure.inFlight != null || token.isBlank() || account.isBlank()) continue;
				departure.token = token;
				departure.expired = false;
			}
		}
		due.forEach(Runnable::run);
		pump(departure -> departure.token.equals(token), disconnectWithdraws);
	}

	/** Sends what is due while preserving the order of writes that could affect the same place. */
	private void pump(java.util.function.Predicate<Departure> which, boolean disconnectWithdraws) {
		List<Departure> due = new ArrayList<>();
		synchronized (this) {
			long now = clock.getAsLong();
			// Older backends can discard a different place's buffered report on departure.
			if (!disconnectWithdraws && !reports.isEmpty()) return;
			for (Departure departure : departures) {
				if (departure.inFlight == null && !departure.expired && now >= departure.retryAt
					&& which.test(departure) && reports.stream().noneMatch(report ->
						samePlace(departure.place, report.place) || now - report.sentAt < REPORT_GRACE_MS)
					&& begin(departure)) due.add(departure);
			}
		}
		due.forEach(this::attempt);
	}

	/**
	 * Sends a presence report in order with the departures. One for the same place drops
	 * its retry before the report goes out and waits for a request already in flight; one
	 * for another place waits only briefly, because an older backend may drop it along with
	 * the place left, and ends the retries once acknowledged, because until then the backend
	 * still has the player where they were.
	 */
	CompletableFuture<Boolean> report(String token, SharingWorldContext place, Supplier<CompletableFuture<Boolean>> send) {
		long sentIn;
		CompletableFuture<Void> wait = null;
		synchronized (this) {
			sentIn = epoch;
			supersede(old -> samePlace(old.place, place));
			for (List<Departure> sent : List.of(departures, settling)) for (Departure departure : sent) {
				if (departure.inFlight == null) continue;
				CompletableFuture<Void> settled = guards(departure.place, place) ? departure.inFlight : departure.yielded;
				wait = wait == null ? settled : CompletableFuture.allOf(wait, settled);
			}
		}
		return wait == null ? sendReport(token, place, sentIn, send)
			: wait.thenCompose(ignored -> sendReport(token, place, sentIn, send));
	}

	private CompletableFuture<Boolean> sendReport(String token, SharingWorldContext place, long sentIn,
		Supplier<CompletableFuture<Boolean>> send) {
		Held report;
		synchronized (this) {
			if (epoch != sentIn)
				return CompletableFuture.failedFuture(new IllegalStateException("Sharing context changed."));
			report = new Held(token, place, clock.getAsLong());
			reports.add(report);
			held.removeIf(other -> !other.token.equals(token) || guards(other.place, place));
			// One fewer than can be departing: leaving adds the selected place, and must not push out
			// the first of these, which is the one acknowledged.
			if (held.size() >= MAX_PLACES - 1) held.remove(1);
			held.add(report);
		}
		CompletableFuture<Boolean> answer;
		try {
			answer = java.util.Objects.requireNonNull(send.get());
		} catch (Throwable error) {
			// Whatever it was, the report must not stay in flight.
			answer = CompletableFuture.failedFuture(error);
		}
		return answer.whenComplete((online, error) -> {
			synchronized (this) {
				reports.remove(report);
				// A report sent before the player left says nothing about the departure.
				if (error == null && Boolean.TRUE.equals(online) && epoch == sentIn) {
					supersede(old -> true);
					int at = held.indexOf(report);
					if (at > 0) held.subList(0, at).clear();
				}
			}
			// A departure made while this was in flight waited for it.
			pump(departure -> departure.attempts == 0, false);
		});
	}

	private boolean begin(Departure departure) {
		long inFlight = settling.size() + departures.stream().filter(other -> other.inFlight != null).count();
		if (inFlight >= MAX_IN_FLIGHT) return false;
		departure.inFlight = new CompletableFuture<>();
		departure.yielded = new CompletableFuture<>();
		departure.sentAt = clock.getAsLong();
		return true;
	}

	private void attempt(Departure departure) {
		CompletableFuture<Void> attempt;
		synchronized (this) { attempt = departure.inFlight; }
		CompletableFuture<Void> answer;
		try {
			answer = java.util.Objects.requireNonNull(request.send(departure.token, departure.place));
		} catch (Throwable error) {
			answer = CompletableFuture.failedFuture(error);
		}
		answer.whenComplete((ignored, error) -> finished(departure, attempt, error));
	}

	private void finished(Departure departure, CompletableFuture<Void> attempt, Throwable error) {
		CompletableFuture<Void> yielded;
		synchronized (this) {
			// The late answer of an attempt already given up.
			if (attempt == null || departure.inFlight != attempt) return;
			departure.inFlight = null;
			yielded = departure.yielded;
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
		yielded.complete(null);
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
