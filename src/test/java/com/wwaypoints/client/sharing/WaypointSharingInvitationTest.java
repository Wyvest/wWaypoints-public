package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSharingInvitationTest {
	@Test
	void folderInvitationsAreVisibleAcrossDimensionsButOneTimeSharesStayScoped() {
		for (WaypointSharingService.InvitationType type : WaypointSharingService.InvitationType.values()) {
			var invitation = new WaypointSharingService.Invitation("id", type,
				WaypointSharingService.InvitationDirection.INCOMING, "Host", "Friend", "", "Folder",
				"minecraft:overworld", 60_000L, null);
			assertTrue(invitation.visibleInDimension("minecraft:overworld"));
			assertEquals(type != WaypointSharingService.InvitationType.WAYPOINTS,
				invitation.visibleInDimension("minecraft:the_nether"));
		}
	}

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

	@Test
	void acceptedFolderMemberWinsOverAStaleOutgoingInvitationSnapshot() {
		WaypointSharingService.Invitation accepted = folderInvitation("folder", "Joined");
		WaypointSharingService.Invitation waiting = folderInvitation("folder", "Waiting");
		WaypointSharingService.Invitation otherFolder = folderInvitation("other", "Joined");
		var people = new WaypointSharingService.FolderPeople(
			"Owner", List.of("joined"), true, true, Map.of("joined", true));

		assertEquals(List.of(waiting, otherFolder), SharedFolderInvitationReconciler.withoutAcceptedMembers(
			List.of(accepted, waiting, otherFolder), Map.of("folder", people)));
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

	private static WaypointSharingService.Invitation folderInvitation(String id, String recipient) {
		return new WaypointSharingService.Invitation(
			id, WaypointSharingService.InvitationType.SHARED_FOLDER,
			WaypointSharingService.InvitationDirection.OUTGOING, "Owner", recipient,
			"", "Folder", "minecraft:overworld", 60_000L, new JsonObject()
		);
	}
}
