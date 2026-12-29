package com.wwaypoints.client.hoplite;

/** The one waiting folder invitation whose sender is not known to be in the native party. */
final class HopliteHeldInvitation {
	/** As long as the backend keeps an invitation. */
	static final long HOLD_MS = 60_000L;
	private String id = "";
	private long since;

	void observe(String invitationId, long now) {
		if (id.equals(invitationId)) return;
		id = invitationId;
		since = now;
	}

	boolean holding(long now) { return !id.isEmpty() && now - since < HOLD_MS; }

	void clear() { id = ""; }
}
