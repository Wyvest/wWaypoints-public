package com.wwaypoints.client.sharing;

/** Membership copy uses the backend's sharing entitlement, independently of the tier price. */
public final class SharingMembershipStatus {
	private SharingMembershipStatus() { }

	public static String description(SharingAuthService.Snapshot account) {
		if (account.paid()) return "Waypoint sharing active. " + tier(account.membershipTier());
		return SharingCreditPolicy.unlimited() ? "Free sharing trial. " + SharingCreditPolicy.trialDescription() : unavailable(account.membershipTier());
	}

	public static String unavailable(String membershipTier) {
		if (membershipTier != null && membershipTier.strip().equalsIgnoreCase("Early Access")) {
			return "Ineligible plan for waypoint sharing: Early Access. Upgrade to a tier with wWaypoint Sharing.";
		}
		return "Sharing membership inactive. Free accounts own 1 shared folder and can send to members. Choose a Sharing tier for unlimited sends and 10 folders.";
	}

	private static String tier(String value) {
		return value == null || value.isBlank() ? "Patreon is connected to this Minecraft account."
			: value + ". Patreon is connected to this Minecraft account.";
	}
}
