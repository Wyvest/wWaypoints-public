package com.wwaypoints.client.sharing;

/** Process-wide release availability, independent of player settings and account entitlement. */
public final class SharingAvailability {
	public static final String OUTDATED_HINT = "Please update wWaypoints to use sharing features.";
	static final String UNAVAILABLE_DETAIL = "Sharing is currently unavailable for this version. No update is available right now. Restart Minecraft to check again.";

	private SharingAvailability() { }

	/** A retired release remains blocked until the next game launch. This never starts a request. */
	public static boolean blocked() { return SharingLaunchGate.SHARED.deprecated(); }

	/** Compatibility name for existing gates; a block does not necessarily mean an update exists. */
	public static boolean outdated() { return blocked(); }

	public static boolean updateAvailable() {
		return blocked() && SharingLaunchGate.SHARED.blockReason() == SharingBlockReason.UPDATE_REQUIRED;
	}

	public static String title() { return updateAvailable() ? "Update required" : "Sharing unavailable"; }
	public static String detail() {
		return updateAvailable() ? "Update wWaypoints to use sharing features."
			: UNAVAILABLE_DETAIL;
	}
	public static String hint() {
		return updateAvailable() ? OUTDATED_HINT : "Sharing is unavailable for this client.";
	}

	/** Notification topics supplied by the backend or its connection lifecycle. */
	public static boolean backendNotice(String topic) {
		return topic != null && switch (topic) {
			case "backend", "connection", "delivery", "invitations", "folder-sync", "party", "preset-invitations" -> true;
			default -> false;
		};
	}
}
