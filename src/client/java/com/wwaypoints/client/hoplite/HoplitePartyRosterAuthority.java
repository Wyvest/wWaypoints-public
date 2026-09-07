package com.wwaypoints.client.hoplite;

/** Tracks whether the last complete party roster is still safe for destructive reconciliation. */
final class HoplitePartyRosterAuthority {
	private static final long MAX_AGE_MS = 90_000L;
	private long observedAt;

	void observed(long now) {
		observedAt = now;
	}

	void invalidate() {
		observedAt = 0L;
	}

	boolean fresh(long now) {
		return observedAt > 0L && now >= observedAt && now - observedAt <= MAX_AGE_MS;
	}
}
