package com.wwaypoints.client.sharing;

/** Coalesces real invalidations; a successful read never schedules another read. */
final class PushRefreshSchedule {
	private static final int MAX_ATTEMPTS = 3;
	private final long minimumIntervalMillis;
	private int requested, attempts;
	private long generation, retryAt, nextReadAt;

	PushRefreshSchedule() { this(0); }
	PushRefreshSchedule(long minimumIntervalMillis) { this.minimumIntervalMillis = minimumIntervalMillis; }

	void request(int scope) {
		if (scope == 0) return;
		requested |= scope;
		attempts = 0;
		generation++;
	}

	Ticket begin(long now) { return begin(now, 0); }

	/** As {@link #begin(long)}, spacing reads at least {@code spacingMillis} apart when that is longer. */
	Ticket begin(long now, long spacingMillis) {
		if (requested == 0 || now < retryAt || now < nextReadAt) return null;
		Ticket ticket = new Ticket(generation, requested);
		requested = 0;
		attempts++;
		nextReadAt = now + Math.max(minimumIntervalMillis, Math.max(0, spacingMillis));
		return ticket;
	}

	void complete(Ticket ticket, boolean failed, long now, long serverDelay) {
		if (ticket.generation != generation) return;
		if (failed && attempts < MAX_ATTEMPTS) {
			requested |= ticket.scope;
			retryAt = now + Math.max(Math.max(2_000L, SharingStreamPace.current().retryMillis()), serverDelay);
		}
	}

	boolean requested() { return requested != 0; }

	void reset() {
		generation++;
		requested = attempts = 0;
		retryAt = nextReadAt = 0L;
	}

	record Ticket(long generation, int scope) { }
}
