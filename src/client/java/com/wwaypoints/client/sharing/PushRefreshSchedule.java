package com.wwaypoints.client.sharing;

/** Coalesces real invalidations; a successful read never schedules another read. */
final class PushRefreshSchedule {
	private static final int MAX_ATTEMPTS = 3;
	private int requested, attempts;
	private long generation, retryAt;

	void request(int scope) {
		if (scope == 0) return;
		requested |= scope;
		attempts = 0;
		generation++;
	}

	Ticket begin(long now) {
		if (requested == 0 || now < retryAt) return null;
		Ticket ticket = new Ticket(generation, requested);
		requested = 0;
		attempts++;
		return ticket;
	}

	void complete(Ticket ticket, boolean failed, long now, long serverDelay) {
		if (ticket.generation != generation) return;
		if (failed && attempts < MAX_ATTEMPTS) {
			requested |= ticket.scope;
			retryAt = now + Math.max(2_000L, serverDelay);
		}
	}

	boolean requested() { return requested != 0; }

	void reset() {
		generation++;
		requested = attempts = 0;
		retryAt = 0L;
	}

	record Ticket(long generation, int scope) { }
}
