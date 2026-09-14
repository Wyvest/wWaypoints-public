package com.wwaypoints.client.hoplite;

import com.wwaypoints.client.sharing.WaypointSharingService.Invitation;
import com.wwaypoints.client.sharing.WaypointSharingService.InvitationDirection;
import com.wwaypoints.client.sharing.WaypointSharingService.InvitationType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HoplitePartyInvitationsTest {
	@Test
	void partyRequestsNeverAppearInTheManualInboxWithoutHidingOtherSharing() {
		var incoming = invitation(InvitationType.PARTY, InvitationDirection.INCOMING);
		var outgoing = invitation(InvitationType.PARTY, InvitationDirection.OUTGOING);
		var waypoint = invitation(InvitationType.WAYPOINTS, InvitationDirection.INCOMING);
		var folder = invitation(InvitationType.SHARED_FOLDER, InvitationDirection.OUTGOING);
		var all = List.of(incoming, outgoing, waypoint, folder);

		assertEquals(List.of(waypoint, folder), HoplitePartyIntegration.visibleInvitations(all));
	}

	@Test
	void stalePartyAcceptanceRequiresActiveHopliteManagement() {
		var party = invitation(InvitationType.PARTY, InvitationDirection.INCOMING);
		assertFalse(HoplitePartyIntegration.allowsInvitationResponse(party, true, false));
		assertTrue(HoplitePartyIntegration.allowsInvitationResponse(party, true, true));
		assertTrue(HoplitePartyIntegration.allowsInvitationResponse(party, false, false));
	}

	@Test
	void ordinarySharingResponsesRemainAvailableWithAndWithoutHoplite() {
		for (var type : List.of(InvitationType.WAYPOINTS, InvitationType.SHARED_FOLDER)) {
			var invitation = invitation(type, InvitationDirection.INCOMING);
			for (boolean managed : List.of(false, true)) {
				assertTrue(HoplitePartyIntegration.allowsInvitationResponse(invitation, true, managed));
				assertTrue(HoplitePartyIntegration.allowsInvitationResponse(invitation, false, managed));
			}
		}
	}

	private static Invitation invitation(InvitationType type, InvitationDirection direction) {
		return new Invitation(type + "-" + direction, type, direction, "Sender", "Recipient", "",
			"Folder", "minecraft:overworld", 0L, null);
	}
}
