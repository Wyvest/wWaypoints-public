package com.wwaypoints.client.sharing;

/** Publishes location/visibility changes; socket ownership supplies liveness. */
final class SharingPresenceSchedule {
	private static final long RETRY_MS = 1_000;
	static final int MAX_ATTEMPTS = 5;
	private SharingWorldContext requested, exhausted;
	private long retryAt, generation;
	private int failures;
	private boolean pending;

	long begin(SharingWorldContext context, long now) {
		if (pending || now < retryAt) return 0;
		if (exhausted != null) {
			if (exhausted.equals(context)) return 0;
			exhausted = null;
			failures = 0;
		}
		if (context.equals(requested) && failures == 0) return 0;
		if (!context.equals(requested)) failures = 0;
		requested = context;
		pending = true;
		return ++generation;
	}

	void completed(long request, boolean success, long now) { completed(request, success, now, 0); }

	void completed(long request, boolean success, long now, long serverDelayMs) {
		if (request != generation) return;
		pending = false;
		if (success) {
			failures = 0;
			exhausted = null;
			return;
		}
		retryAt = now + Math.max(RETRY_MS, Math.max(0, serverDelayMs));
		if (++failures >= MAX_ATTEMPTS) exhausted = requested;
	}

	void clear() {
		generation++;
		requested = exhausted = null;
		retryAt = 0;
		failures = 0;
		pending = false;
	}
}
