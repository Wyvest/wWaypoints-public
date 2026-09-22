package com.wwaypoints.client.sharing;

/** Publishes roster changes promptly while keeping idle heartbeats and failure retries bounded. */
final class SharingPresenceSchedule {
	private static final long HEARTBEAT_MS = 30_000;
	private static final long CHANGE_SPACING_MS = 2_000;
	private static final long RETRY_MS = 1_000;
	/** Consecutive failed publishes before a location is abandoned; matches OneTimeSendAttempt. */
	static final int MAX_ATTEMPTS = 5;
	private SharingWorldContext requested;
	private SharingWorldContext exhausted;
	private long nextHeartbeat;
	private long nextAllowed;
	private long retryAt;
	private long generation;
	private int failures;
	private boolean pending;

	long begin(SharingWorldContext context, long now) {
		if (pending || now < retryAt) return 0;
		// A location that has already failed MAX_ATTEMPTS times in a row is not published again.
		// Repeating a request the backend has refused five times will not make it succeed, and a
		// client that keeps asking is the thing that turns a busy server into an unreachable one.
		// Moving somewhere else is new information, so it clears the count and publishes again.
		if (exhausted != null) {
			if (exhausted.sameLocation(context)) return 0;
			exhausted = null;
			failures = 0;
		}
		// Coalesce tab-list churn, but publish a new location immediately.
		if (context.sameLocation(requested)
			&& (now < nextAllowed || context.equals(requested) && now < nextHeartbeat)) return 0;
		requested = context;
		nextHeartbeat = now + HEARTBEAT_MS;
		nextAllowed = now + CHANGE_SPACING_MS;
		pending = true;
		return ++generation;
	}

	void completed(long request, boolean success, long now) {
		completed(request, success, now, 0);
	}

	/**
	 * serverDelayMs is the backend's own Retry-After hint, in milliseconds, or 0 when it did not
	 * send one. Honouring it matters because the fixed retry below is shorter than the delay the
	 * server asks for: a client that ignores the hint answers a rejection with a request sooner
	 * than the one that was just refused, and every rejected client does it at the same moment.
	 */
	void completed(long request, boolean success, long now, long serverDelayMs) {
		if (request != generation) return;
		pending = false;
		if (success) {
			failures = 0;
			exhausted = null;
			return;
		}
		retryAt = now + Math.max(RETRY_MS, Math.max(0, serverDelayMs));
		nextAllowed = retryAt;
		nextHeartbeat = retryAt;
		if (++failures >= MAX_ATTEMPTS) exhausted = requested;
	}

	void clear() {
		generation++;
		requested = null;
		exhausted = null;
		nextHeartbeat = 0;
		nextAllowed = 0;
		retryAt = 0;
		failures = 0;
		pending = false;
	}
}
