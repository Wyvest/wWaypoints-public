package com.wwaypoints.client.hoplite;

import com.wwaypoints.client.sharing.WaypointSharingService.Invitation;
import com.wwaypoints.client.sharing.WaypointSharingService.InvitationDirection;
import com.wwaypoints.client.sharing.WaypointSharingService.InvitationType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HoplitePartyInvitationsTest {
	@Test
	void managedPartyRequestsAreHiddenInBothDirectionsWithoutHidingOtherSharing() {
		var incoming = invitation(InvitationType.PARTY, InvitationDirection.INCOMING);
		var outgoing = invitation(InvitationType.PARTY, InvitationDirection.OUTGOING);
		var waypoint = invitation(InvitationType.WAYPOINTS, InvitationDirection.INCOMING);
		var folder = invitation(InvitationType.SHARED_FOLDER, InvitationDirection.OUTGOING);
		var all = List.of(incoming, outgoing, waypoint, folder);

		assertEquals(List.of(waypoint, folder), HoplitePartyIntegration.visibleInvitations(all, true));
		assertEquals(all, HoplitePartyIntegration.visibleInvitations(all, false));
	}

	private static Invitation invitation(InvitationType type, InvitationDirection direction) {
		return new Invitation(type + "-" + direction, type, direction, "Sender", "Recipient", "",
			"Folder", "minecraft:overworld", 0L, null);
	}
}
