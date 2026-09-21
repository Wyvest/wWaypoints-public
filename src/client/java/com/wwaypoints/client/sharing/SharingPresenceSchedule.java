package com.wwaypoints.client.sharing;

/** Publishes roster changes promptly while keeping idle heartbeats and failure retries bounded. */
final class SharingPresenceSchedule {
	private static final long HEARTBEAT_MS = 30_000;
	private static final long CHANGE_SPACING_MS = 2_000;
	private static final long RETRY_MS = 1_000;
	private SharingWorldContext requested;
	private long nextHeartbeat;
	private long nextAllowed;
	private long retryAt;
	private long generation;
	private boolean pending;

	long begin(SharingWorldContext context, long now) {
		if (pending || now < retryAt) return 0;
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
		if (request != generation) return;
		pending = false;
		if (!success) { retryAt = now + RETRY_MS; nextAllowed = retryAt; nextHeartbeat = retryAt; }
	}

	void clear() {
		generation++;
		requested = null;
		nextHeartbeat = 0;
		nextAllowed = 0;
		retryAt = 0;
		pending = false;
	}
}
