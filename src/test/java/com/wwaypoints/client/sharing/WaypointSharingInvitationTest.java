package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

	@Test
	void onlyNotifiesOnceForLiveIncomingInvitations() {
		WaypointSharingService.Invitation incoming = invitation(
			"incoming", WaypointSharingService.InvitationDirection.INCOMING, 60_000L);
		WaypointSharingService.Invitation outgoing = invitation(
			"outgoing", WaypointSharingService.InvitationDirection.OUTGOING, 60_000L);
		WaypointSharingService.Invitation expired = invitation(
			"expired", WaypointSharingService.InvitationDirection.INCOMING, 1_000L);
		Set<String> notified = new HashSet<>();

		assertEquals(List.of(incoming), SharingInvitationNotifications.markNewIncoming(
			List.of(incoming, outgoing, expired), notified, 2_000L));
		assertTrue(SharingInvitationNotifications.markNewIncoming(List.of(incoming), notified, 2_000L).isEmpty());
	}

	private static WaypointSharingService.Invitation invitation(
		String id,
		WaypointSharingService.InvitationDirection direction,
		long expiresAtEpochMs
	) {
		return new WaypointSharingService.Invitation(
			id, WaypointSharingService.InvitationType.WAYPOINTS, direction, "Sender", "Recipient",
			"00000000000000000000000000000001", "", "minecraft:overworld", expiresAtEpochMs, new JsonObject()
		);
	}
}
