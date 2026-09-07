package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PartyLocalShellTest {
	@Test
	void paidLocalLeaderIsShownAsConnectedWithoutGrantingCloudEdits() {
		var shell = PartySyncService.Info.localShell(
			"wSmoothie", true, List.of("wSmoothie", "MemberOne"), "folder", "wsmoothie", true);

		assertTrue(shell.ownerWwaypointsUser());
		assertTrue(shell.ownerConnected());
		assertTrue(shell.ownerPaid());
		assertFalse(shell.canEdit());
		assertTrue(shell.localOnly());
	}

	@Test
	void localMemberPresenceDoesNotPretendTheUnregisteredLeaderIsConnected() {
		var shell = PartySyncService.Info.localShell(
			"VanillaLeader", false, List.of("VanillaLeader", "PaidMember"), "folder", "paidmember", true);

		assertFalse(shell.ownerWwaypointsUser());
		assertFalse(shell.ownerConnected());
		assertEquals(Boolean.TRUE, shell.memberConnectedStatus("PaidMember"));
		assertEquals(Boolean.TRUE, shell.memberPaidStatus("PaidMember"));
	}
}
