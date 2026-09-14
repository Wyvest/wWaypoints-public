package com.wwaypoints.client.sharing;

/** Coalesces recovery hints without periodically polling free, local-only parties. */
final class PartyRecoverySchedule {
	private int remaining = 3;
	private long generation;

	void request() { remaining = 3; generation++; }
	long started() { remaining = Math.max(0, remaining - 1); return generation; }
	void throttled(long request) { if (request == generation) remaining = Math.min(3, remaining + 1); }

	boolean completed(long request, boolean failed) {
		if (request != generation) return remaining > 0;
		if (!failed) remaining = 0;
		return remaining > 0;
	}

	boolean canRead(boolean localOnly, boolean paid, boolean acceptedPartyPending) {
		return !localOnly || paid || acceptedPartyPending || remaining > 0;
	}
}
