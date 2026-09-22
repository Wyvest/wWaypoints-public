package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativePartyCleanupTest {
	@Test
	void newRosterDoesNotBypassUnfinishedCloudDeparture() {
		NativePartyCleanup cleanup = new NativePartyCleanup();
		cleanup.confirmed("MemberOne", null, PartySyncService.Info.none(), false);
		assertTrue(cleanup.blocked("memberone"));
		cleanup.resume("MemberOne");
		assertTrue(cleanup.pending("MemberOne"));
		assertTrue(cleanup.blocked("MemberOne"));
	}

	@Test
	void departureIsIsolatedFromOtherAuthenticatedAccounts() {
		NativePartyCleanup cleanup = new NativePartyCleanup();
		cleanup.confirmed("MemberOne", null, PartySyncService.Info.none(), false);
		assertFalse(cleanup.blocked("wSmoothie"));
		assertFalse(cleanup.pending("wSmoothie"));
		cleanup.resume("wSmoothie");
		assertTrue(cleanup.blocked("MemberOne"));
	}
	@Test
	void acceptanceFinishingAfterDepartureIsDiscardedAndKeptForCleanup() {
		NativePartyCleanup cleanup = new NativePartyCleanup();
		var context = new SharingWorldContext("hoplite.gg", "lobby", "overworld", "client", java.util.List.of());
		var attempt = cleanup.beginAcceptance("MemberOne", context.serverKey(), "departed-party");
		cleanup.confirmed("MemberOne", context, PartySyncService.Info.none(), false);
		assertFalse(cleanup.finishAcceptance(attempt));
		cleanup.resume("MemberOne");
		assertTrue(cleanup.pending("MemberOne"));
	}

	@Test
	void departureDoesNotCancelAnotherNetworksAcceptance() {
		NativePartyCleanup cleanup = new NativePartyCleanup();
		var context = new SharingWorldContext("hoplite.gg", "lobby", "overworld", "client", java.util.List.of());
		var attempt = cleanup.beginAcceptance("MemberOne", "another-network", "unrelated-party");
		cleanup.confirmed("MemberOne", context, PartySyncService.Info.none(), false);
		assertTrue(cleanup.finishAcceptance(attempt));
	}

	@Test
	void departureCancelsPendingAcceptanceAcrossHopliteAliases() {
		NativePartyCleanup cleanup = new NativePartyCleanup();
		var context = new SharingWorldContext("alternative-5.hoplite.gg", "lobby", "overworld", "client", java.util.List.of());
		var attempt = cleanup.beginAcceptance("Player", "alternative-1.hoplite.gg", "departed-party");
		cleanup.confirmed("Player", context, PartySyncService.Info.none(), false);
		assertFalse(cleanup.finishAcceptance(attempt));
	}

}
