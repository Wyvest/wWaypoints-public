package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSharingInvitationTest {
	@Test
	void roundsCountdownUpAndExpiresAtDeadline() {
		long deadline = 60_000L;
		WaypointSharingService.Invitation invitation = new WaypointSharingService.Invitation(
			"id", WaypointSharingService.InvitationType.WAYPOINTS,
			WaypointSharingService.InvitationDirection.INCOMING, "Sender", "Recipient",
			"00000000000000000000000000000001", "", "minecraft:overworld", deadline, new JsonObject()
		);

		assertEquals(60L, invitation.secondsRemaining(0L));
		assertEquals(1L, invitation.secondsRemaining(59_001L));
		assertFalse(invitation.expired(59_999L));
		assertTrue(invitation.expired(deadline));
		assertEquals(0L, invitation.secondsRemaining(deadline));
	}
}
