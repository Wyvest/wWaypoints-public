package com.wwaypoints.client.sharing;

/** Publishes location/visibility changes; socket ownership supplies liveness. */
final class SharingPresenceSchedule {
	private static final long RETRY_MS = 1_000;
	static final int MAX_ATTEMPTS = 5;
	/**
	 * Gap between tab-list-only publications that go over HTTP, whatever pace was asked.
	 *
	 * The backend's pace reaches a client over the stream, so a client without one
	 * ran at the five-second idle default exactly when the backend was overloaded.
	 * It is also the ceiling: the backend forgets a player after 45 s without a report, and
	 * the pace it asks for when busiest is exactly that. A location change is never held back.
	 */
	static final long HTTP_VISIBLE_ONLY_MS = 30_000L;
	private SharingWorldContext requested, exhausted;
	private long retryAt, generation, lastBeganAt;
	private int failures;
	private boolean pending;

	long begin(SharingWorldContext context, long now) { return begin(context, now, 0); }

	/** The tab-list-only spacing: the backend's pace on the socket, the fixed HTTP spacing otherwise. */
	static long visibleOnlySpacing(boolean socketCarriesPresence, long pacedMillis) {
		return socketCarriesPresence ? pacedMillis : HTTP_VISIBLE_ONLY_MS;
	}

	/**
	 * Starts a publication if the context needs one.
	 *
	 * {@code visibleOnlySpacingMs} spaces out changes that move only the tab list.
	 * They are the common case on a busy server and the least valuable one, since
	 * where the player is has not changed, so the backend sets how far apart they
	 * may be. A change of location is never held back by it.
	 */
	long begin(SharingWorldContext context, long now, long visibleOnlySpacingMs) {
		if (pending || now < retryAt) return 0;
		if (exhausted != null) {
			if (exhausted.equals(context)) return 0;
			exhausted = null;
			failures = 0;
		}
		if (context.equals(requested) && failures == 0) return 0;
		if (failures == 0 && requested != null && context.sameLocation(requested)
			&& now < lastBeganAt + Math.max(0, visibleOnlySpacingMs)) return 0;
		if (!context.equals(requested)) failures = 0;
		requested = context;
		lastBeganAt = now;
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
		retryAt = now + Math.max(Math.max(RETRY_MS, SharingStreamPace.current().retryMillis()), Math.max(0, serverDelayMs));
		if (++failures >= MAX_ATTEMPTS) exhausted = requested;
	}

	void clear() {
		generation++;
		requested = exhausted = null;
		retryAt = 0;
		lastBeganAt = 0;
		failures = 0;
		pending = false;
	}
}
