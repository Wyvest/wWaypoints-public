package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharingMembershipStatusTest {
	@Test void eligibleTiersDescribeSharingRatherThanPrice() {
		for (String tier : new String[]{"wWaypoint Sharing", "Early Access + wWaypoint Sharing"}) {
			String text = SharingMembershipStatus.description(account(true, tier));
			assertTrue(text.startsWith("Waypoint sharing active."));
			assertTrue(text.contains(tier));
			assertFalse(text.contains("Paid plan"));
		}
	}

	@Test void earlyAccessShowsUpgradeReason() {
		String text = SharingMembershipStatus.description(account(false, "Early Access"));
		assertTrue(text.contains("Ineligible plan"));
		assertTrue(text.contains("Upgrade"));
	}

	@Test void backendDecisionWinsOverTierTitleAndUnknownMembershipsAreNotCalledEligible() {
		assertTrue(SharingMembershipStatus.description(account(false, "wWaypoint Sharing")).startsWith("Sharing membership inactive."));
		assertTrue(SharingMembershipStatus.description(account(false, "")).startsWith("Sharing membership inactive."));
		assertTrue(SharingMembershipStatus.description(account(true, "Early Access")).startsWith("Waypoint sharing active."));
	}

	private static SharingAuthService.Snapshot account(boolean paid, String tier) {
		return new SharingAuthService.Snapshot(SharingAuthService.Status.SIGNED_IN, paid, true, tier, "", "Player", "");
	}
}
