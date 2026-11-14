package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

/**
 * Asks the backend, once per launch, whether this release is still served, and
 * keeps every other backend request closed until it has been told.
 *
 * The answer is held in memory only. Nothing is written to disk, so a release
 * that was switched off while the game was closed is discovered at the next
 * launch, and one that is switched back on is not stranded by a stale file.
 *
 * Until the answer arrives the gate is closed, and a deprecated answer closes it
 * for the rest of the process: no authentication, no socket, no presence, no
 * activity report. That is the point of asking first. A client that is refused
 * after it has already connected has done the expensive thing, and a refused
 * fleet that retries is what a cut-off has to avoid causing.
 *
 * The check itself obeys the same rules as everything else. A 429 or a server
 * error arms a cooldown from Retry-After, falling back to exponential backoff
 * with jitter, and only one check is ever in flight. A request that cannot be
 * answered is retried; it is never treated as permission to proceed, with one
 * exception: a backend that does not know the route at all (404) predates the
 * check, so it has nothing to deprecate this release with.
 */
final class SharingLaunchGate {
	static final SharingLaunchGate SHARED = new SharingLaunchGate(SharingLaunchGate::httpProbe,
		System::currentTimeMillis, () -> ThreadLocalRandom.current().nextDouble());

	private static final long MAX_DELAY_MS = 5 * 60_000L;
	private static final long BASE_DELAY_MS = 2_000L;

	/** One attempt at the check. Completes with the verdict or fails. */
	interface Probe {
		CompletableFuture<Verdict> check();
	}

	record Verdict(boolean deprecated, long retryAfterMillis, SharingBlockReason reason) {
		Verdict(boolean deprecated, long retryAfterMillis) { this(deprecated, retryAfterMillis, SharingBlockReason.UPDATE_REQUIRED); }
	}

	/** Why a check failed, and how long the backend asked us to wait. */
	static final class ProbeFailure extends RuntimeException {
		private final long retryAfterMillis;
		ProbeFailure(String message, long retryAfterMillis) {
			super(message);
			this.retryAfterMillis = retryAfterMillis;
		}
		long retryAfterMillis() { return retryAfterMillis; }
	}

	private enum State { UNCHECKED, CHECKING, SUPPORTED, DEPRECATED }

	private final Probe probe;
	private final LongSupplier clock;
	private final java.util.function.DoubleSupplier random;
	private State state = State.UNCHECKED;
	private SharingBlockReason blockReason = SharingBlockReason.UPDATE_REQUIRED;
	private long nextAttemptAt;
	private int failures;

	SharingLaunchGate(Probe probe, LongSupplier clock, java.util.function.DoubleSupplier random) {
		this.probe = probe;
		this.clock = clock;
		this.random = random;
	}

	/**
	 * Whether backend requests may be made. Also the thing that starts the check:
	 * every caller is a tick, so the first one after launch begins it and a failed
	 * check is retried by whichever tick comes next once its cooldown has passed.
	 */
	boolean open() {
		CompletableFuture<Verdict> attempt = null;
		synchronized (this) {
			if (state == State.SUPPORTED) return true;
			if (state == State.DEPRECATED || state == State.CHECKING) return false;
			if (clock.getAsLong() < nextAttemptAt) return false;
			state = State.CHECKING;
			try {
				attempt = probe.check();
			} catch (RuntimeException error) {
				attempt = CompletableFuture.failedFuture(error);
			}
		}
		attempt.whenComplete(this::finished);
		return false;
	}

	synchronized boolean deprecated() { return state == State.DEPRECATED; }
	synchronized SharingBlockReason blockReason() { return blockReason; }

	/** Explicit metadata may refine a block, but it never reopens this process. */
	synchronized void markBlocked(SharingBlockReason reason) {
		blockReason = java.util.Objects.requireNonNull(reason);
		state = State.DEPRECATED;
	}

	/** Closes the gate so nothing further is sent this launch. */
	void latchDeprecated() {
		synchronized (this) { state = State.DEPRECATED; }
	}

	/** Test seam: behave as if the launch check had passed. */
	synchronized void assumeSupported() { state = State.SUPPORTED; blockReason = SharingBlockReason.UPDATE_REQUIRED; }

	/** Test seam: forget everything, as at a fresh launch. */
	synchronized void forget() {
		state = State.UNCHECKED;
		blockReason = SharingBlockReason.UPDATE_REQUIRED;
		nextAttemptAt = 0L;
		failures = 0;
	}

	/** Milliseconds until a check may next be tried; zero while open or in flight. */
	synchronized long waitMillis() {
		return state == State.UNCHECKED ? Math.max(0, nextAttemptAt - clock.getAsLong()) : 0;
	}

	/**
	 * A later response proved the release is no longer served (for example the
	 * operator switched it off while the game was running). Latches like a
	 * deprecated launch check.
	 */
	void markDeprecated() {
		synchronized (this) {
			if (state == State.DEPRECATED) return;
			state = State.DEPRECATED;
		}
	}

	/** Throws what a caller that cannot proceed should surface. */
	void require() {
		if (!open()) throw closedError();
	}

	/**
	 * What a request that was refused locally reports. Deprecated is final for this
	 * launch; anything else is a short wait for the check to finish or be retried.
	 */
	SharingApiClient.SharingApiException closedError() {
		if (deprecated()) {
			return new SharingApiClient.SharingApiException(SharingRetryBackoff.DEPRECATED,
				blockReason() == SharingBlockReason.UPDATE_REQUIRED ? "client_outdated" : "client_blocked", 3_600_000L);
		}
		return new SharingApiClient.SharingApiException(503, "sharing_service_unavailable", Math.max(1_000L, waitMillis()), true);
	}

	private void finished(Verdict verdict, Throwable error) {
		synchronized (this) {
			// An in-flight launch answer cannot undo a retirement received from
			// another request or the event stream in the meantime.
			if (state == State.DEPRECATED) return;
			if (error == null && verdict != null) {
				failures = 0;
				state = verdict.deprecated() ? State.DEPRECATED : State.SUPPORTED;
				if (verdict.deprecated()) blockReason = verdict.reason();
			} else {
				Throwable cause = error instanceof java.util.concurrent.CompletionException && error.getCause() != null
					? error.getCause() : error;
				long served = cause instanceof ProbeFailure failure ? failure.retryAfterMillis() : 0L;
				failures = Math.min(failures + 1, 16);
				long backoff = Math.min(MAX_DELAY_MS, BASE_DELAY_MS << Math.min(failures - 1, 8));
				// Full jitter on the exponential part, so a fleet that failed together
				// does not retry together. A served Retry-After is a floor, never a hint.
				long jittered = (long) (backoff * (0.5 + 0.5 * Math.max(0, Math.min(1, random.getAsDouble()))));
				long delay = Math.max(jittered, served);
				if (served > 0) delay += (long) (Math.max(0, Math.min(1, random.getAsDouble())) * Math.min(5_000L, served / 5));
				nextAttemptAt = clock.getAsLong() + delay;
				state = State.UNCHECKED;
			}
		}
	}

	private static CompletableFuture<Verdict> httpProbe() {
		HttpRequest request = HttpRequest.newBuilder(statusUri()).timeout(Duration.ofSeconds(8))
			.header("X-WSmoothie-Client", "wWaypoints")
			.header("X-WWaypoints-Version", ClientReleaseVersion.current())
			.header("Accept", "application/json").GET().build();
		return SharingHttpTransport.httpClient().sendAsync(request, HttpResponse.BodyHandlers.ofString())
			.thenApply(response -> verdict(response.statusCode(), response.headers().firstValue("Retry-After").orElse(""), response.body()));
	}

	static URI statusUri() { return SharingBackend.endpoint("/api/v3/client/status"); }

	/** Interprets one answer; separate from the transport so it can be tested directly. */
	static Verdict verdict(int status, String retryAfter, String body) {
		long served = SharingRetryBackoff.parseRetryAfter(retryAfter, System.currentTimeMillis());
		if (status == 404) return new Verdict(false, 0L); // A backend that predates the check.
		if (status == SharingRetryBackoff.DEPRECATED) return new Verdict(true, served, SharingBlockReason.parse(body));
		if (status == 429 || status >= 500 || status != 200) {
			throw new ProbeFailure("status " + status, served);
		}
		try {
			var json = JsonParser.parseString(body).getAsJsonObject();
			boolean blocked = json.has("blocked") && json.get("blocked").getAsBoolean()
				|| json.has("deprecated") && json.get("deprecated").getAsBoolean();
			return new Verdict(blocked, served, SharingBlockReason.parse(json));
		} catch (RuntimeException malformed) {
			throw new ProbeFailure("unreadable status", 0L);
		}
	}
}
