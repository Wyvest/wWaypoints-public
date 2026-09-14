package com.wwaypoints.client.sharing;

/** Publishes roster changes promptly while keeping idle heartbeats and failure retries bounded. */
final class SharingPresenceSchedule {
	private static final long HEARTBEAT_MS = 30_000;
	private static final long CHANGE_SPACING_MS = 250;
	private static final long RETRY_MS = 1_000;
	private SharingWorldContext requested;
	private long nextHeartbeat;
	private long nextAllowed;
	private long generation;
	private boolean pending;

	long begin(SharingWorldContext context, long now) {
		if (pending || now < nextAllowed || context.equals(requested) && now < nextHeartbeat) return 0;
		requested = context;
		nextHeartbeat = now + HEARTBEAT_MS;
		nextAllowed = now + CHANGE_SPACING_MS;
		pending = true;
		return ++generation;
	}

	void completed(long request, boolean success, long now) {
		if (request != generation) return;
		pending = false;
		if (!success) { nextAllowed = now + RETRY_MS; nextHeartbeat = nextAllowed; }
	}

	void clear() {
		generation++;
		requested = null;
		nextHeartbeat = 0;
		nextAllowed = 0;
		pending = false;
	}
}
