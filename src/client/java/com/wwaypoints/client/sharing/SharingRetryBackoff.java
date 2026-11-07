package com.wwaypoints.client.sharing;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;

/** Process-local backpressure shared by all sharing clients. Never queues or replays requests. */
final class SharingRetryBackoff {
	static final SharingRetryBackoff SHARED = new SharingRetryBackoff(
		() -> System.nanoTime() / 1_000_000L, System::currentTimeMillis, () -> ThreadLocalRandom.current().nextDouble(),
		() -> SharingLaunchGate.SHARED.latchDeprecated());
	private static final long MAX_SERVER_DELAY_MS = 86_400_000L;
	private final LongSupplier clock;
	private final LongSupplier wallClock;
	private final DoubleSupplier jitter;
	private final Map<String, Pause> pauses = new LinkedHashMap<>(16, 0.75f, true);
	private long generation;

	/** Told when a response proves the release is no longer served; the running mod's closes the launch gate. */
	private final Runnable onDeprecated;

	SharingRetryBackoff(LongSupplier clock, LongSupplier wallClock, DoubleSupplier jitter) {
		this(clock, wallClock, jitter, () -> { });
	}

	SharingRetryBackoff(LongSupplier clock, LongSupplier wallClock, DoubleSupplier jitter, Runnable onDeprecated) {
		this.clock = clock; this.wallClock = wallClock; this.jitter = jitter; this.onDeprecated = onDeprecated;
	}

	synchronized Ticket begin(String key) {
		return begin(key, true);
	}

	/**
	 * Starts a request, optionally ignoring an active cooldown.
	 *
	 * The cooldown is keyed per account, not per endpoint, so anything that
	 * throttles arms it for every sharing call that account makes. That is right
	 * for event-triggered background work: if presence is being refused, sending
	 * the next sync immediately helps nobody. A cooldown alone never creates demand.
	 *
	 * It is wrong for something a person just clicked. A throttled background read
	 * would refuse a folder creation locally, without a request ever leaving the
	 * machine, and report "Sharing is busy, try again in 5 seconds" on what was
	 * genuinely the player's first attempt. A timeout is recorded as a 503 here,
	 * so a single slow create also poisoned every later attempt with "sharing is
	 * temporarily unavailable".
	 *
	 * A deliberate action therefore gets to ask. The server still refuses it if
	 * it must, which is an honest answer rather than a local guess, and a person
	 * pressing a button is not a rate worth defending against. Failures and
	 * successes still update the cooldown either way, so background traffic keeps
	 * backing off exactly as before.
	 */
	synchronized Ticket begin(String key, boolean respectCooldown) {
		if (respectCooldown) check(key);
		return new Ticket(key, generation, clock.getAsLong());
	}

	synchronized void check(String key) {
		Pause pause = pauses.get(key);
		long remaining = remaining(key);
		if (remaining > 0) throw new SharingApiClient.SharingApiException(pause.status(), pause.code(), remaining, true);
	}

	synchronized long remaining(String key) {
		Pause pause = pauses.get(key);
		return pause == null ? 0 : Math.max(0, pause.until() - clock.getAsLong());
	}

	synchronized void validate(Ticket ticket) {
		if (ticket.generation() != generation) throw new CancellationException("Sharing context changed");
	}

	/** Old account/world completions cannot establish a cooldown or replay work in a new context. */
	synchronized void invalidateRequests() { generation++; }

	synchronized void response(Ticket ticket, int status, String retryAfter) {
		validate(ticket);
		Pause previous = pauses.get(ticket.key());
		if (status == 429 || status == DEPRECATED || transientStatus(status)) {
			long now = clock.getAsLong();
			int failures = previous == null || now - previous.until() > 60_000 ? 1 : Math.min(6, previous.failures() + 1);
			long fallback = Math.min(60_000L, 2_000L << (failures - 1));
			long delay = Math.max(fallback, parseRetryAfter(retryAfter, wallClock.getAsLong()));
			delay += (long) (Math.max(0, Math.min(1, jitter.getAsDouble())) * Math.min(1_000, delay / 5));
			long until = Math.max(previous == null ? now : previous.until(), now + delay);
			boolean switchedOff = status == 429 && parseRetryAfter(retryAfter, wallClock.getAsLong()) >= SWITCHED_OFF_MS;
			String code = status == DEPRECATED || switchedOff ? "client_outdated"
				: status == 429 ? "sharing_rate_limited"
				: status == 503 && retryAfter != null && !retryAfter.isBlank() ? "sharing_limits_unavailable" : "sharing_service_unavailable";
			pauses.put(ticket.key(), new Pause(until, failures, status, code));
			while (pauses.size() > 16) pauses.remove(pauses.keySet().iterator().next());
			// A deprecation the player never sees is useless: sharing would simply
			// stop working with no explanation anywhere. Every other pause here is
			// transient and not worth interrupting for.
			if (status == DEPRECATED) { onDeprecated.run(); announceDeprecated(); }
			// The backend refuses a release it has switched off with a 429 and a
			// Retry-After of an hour, which is the one refusal older clients back off
			// from. No genuine rate limit asks for that long, so it is read the same
			// way as a 426: this release is done, and nothing more is sent.
			else if (switchedOff) {
				onDeprecated.run();
				announceDeprecated();
			}
			throw new SharingApiClient.SharingApiException(status, code, until - now);
		}
		// A success already in flight before a 429 cannot erase that newer cooldown.
		if (status >= 200 && status < 400 && previous != null && ticket.startedAt() >= previous.until()) pauses.remove(ticket.key());
	}

	/** Transport failure is ambiguous for writes: pause subsequent work, never replay the request. */
	synchronized void failure(Ticket ticket, Throwable error) {
		Throwable cause = cause(error);
		if (cause instanceof java.io.IOException || cause instanceof java.util.concurrent.TimeoutException) {
			try { response(ticket, 503, ""); }
			catch (SharingApiClient.SharingApiException paused) { paused.initCause(cause); throw paused; }
		}
	}

	/**
	 * The backend's answer to a client it no longer serves.
	 *
	 * 426 Upgrade Required is the registered status for exactly this, and it is
	 * recognised here so a future deprecation can use it rather than borrowing
	 * 429. The distinction matters because 429 means "you are asking too often",
	 * which is a passing condition, whereas this one is settled until the player
	 * updates: the message should say so instead of promising it will work again
	 * shortly.
	 *
	 * Note the ordering constraint this creates. A deprecation signal has to be
	 * understood by the version being deprecated, so the code that honours it
	 * must ship before it is ever used. 0.8.0 does not know 426 and treated it as
	 * a plain error, ignoring the Retry-After entirely and retrying on its normal
	 * schedule; when the cutoff first went live that took arrival rate from about
	 * 800 requests a second to 5,856. Cutting 0.8.0 off therefore has to keep
	 * using 429. This exists so the release after next does not have that
	 * problem.
	 */
	static final int DEPRECATED = 426;
	/** A 429 asking for at least this long is the backend retiring a release, not throttling it. */
	static final long SWITCHED_OFF_MS = 3_600_000L;

	/** Test seam, so the deprecation notice can be observed without a game. */
	static java.util.function.Consumer<String> deprecationSink =
		text -> com.wwaypoints.client.screen.UiToast.post(
			"backend", "wBackend", text, com.wwaypoints.client.screen.UiToast.Level.BAD,
			com.wwaypoints.client.screen.UiToast.Icon.CONNECTION, System.currentTimeMillis());

	private static void announceDeprecated() {
		var sink = deprecationSink;
		if (sink != null) sink.accept(SharingFailureMessages.OUTDATED);
	}

	private static boolean transientStatus(int status) {
		// 408 and 425 are the server or a proxy declining to handle this request now; like a 5xx
		// they say nothing about the request being wrong, so the client waits and tries again.
		return status == 408 || status == 425 || status == 500 || status == 502 || status == 503 || status == 504;
	}

	static long parseRetryAfter(String value, long now) {
		if (value == null || value.isBlank()) return 0;
		try {
			if (value.trim().matches("[0-9]+")) {
				return new java.math.BigInteger(value.trim()).min(java.math.BigInteger.valueOf(MAX_SERVER_DELAY_MS / 1_000)).longValue() * 1_000;
			}
			Instant date = ZonedDateTime.parse(value.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
			return Math.max(0, Math.min(MAX_SERVER_DELAY_MS, date.toEpochMilli() - now));
		} catch (RuntimeException ignored) { return 0; }
	}

	/** Whether the backend has stopped serving this release. */
	static boolean isDeprecated(Throwable error) {
		Throwable cause = cause(error);
		return cause instanceof SharingApiClient.SharingApiException api
			&& (api.statusCode() == DEPRECATED || "client_outdated".equals(api.errorCode()));
	}

	static boolean isThrottled(Throwable error) {
		Throwable cause = cause(error);
		return cause instanceof SharingApiClient.SharingApiException api
			&& (api.statusCode() == 429 || transientStatus(api.statusCode()) && api.retryAfterMillis() > 0);
	}

	static long retryAfterMillis(Throwable error) {
		Throwable cause = cause(error);
		return isThrottled(cause) ? Math.max(1_000, ((SharingApiClient.SharingApiException) cause).retryAfterMillis()) : 0;
	}

	/** Only admission rejection proves an attempted mutation did not commit. */
	static boolean rejectedBeforeCommit(Throwable error) {
		Throwable cause = cause(error);
		// A proxy can emit 503 + Retry-After after forwarding the write; that header is not commit proof.
		return cause instanceof SharingApiClient.SharingApiException api && api.statusCode() == 429;
	}

	private static Throwable cause(Throwable error) {
		while ((error instanceof java.util.concurrent.CompletionException || error instanceof java.util.concurrent.ExecutionException)
			&& error.getCause() != null) error = error.getCause();
		return error;
	}

	record Ticket(String key, long generation, long startedAt) { }
	private record Pause(long until, int failures, int status, String code) { }
}
