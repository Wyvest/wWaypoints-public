package com.wwaypoints.client.screen;

import com.google.gson.JsonObject;
import com.wwaypoints.client.sharing.WaypointSharingService.Invitation;
import com.wwaypoints.client.sharing.WaypointSharingService.InvitationDirection;
import com.wwaypoints.client.sharing.WaypointSharingService.InvitationType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SharingInboxItemsTest {
	@Test void aNewOrWithdrawnRequestChangesTheOpenWindow() {
		var inbox = new SharingInboxItems();
		assertTrue(inbox.update(List.of(invite("sent", InvitationDirection.OUTGOING))));
		assertTrue(inbox.update(List.of(invite("sent", InvitationDirection.OUTGOING), invite("new", InvitationDirection.INCOMING))));
		assertEquals(List.of("new", "sent"), inbox.items().stream().map(Invitation::id).toList(), "incoming first");
		assertTrue(inbox.update(List.of(invite("new", InvitationDirection.INCOMING))));
		assertTrue(inbox.update(List.of()), "the last one expired or was withdrawn");
	}

	@Test void theSameRequestsReadAgainChangeNothing() {
		var inbox = new SharingInboxItems();
		assertFalse(inbox.update(List.of()), "still empty");
		inbox.update(List.of(invite("a", InvitationDirection.INCOMING), invite("b", InvitationDirection.OUTGOING)));
		assertFalse(inbox.update(List.of(invite("a", InvitationDirection.INCOMING), invite("b", InvitationDirection.OUTGOING))));
	}

	private static Invitation invite(String id, InvitationDirection direction) {
		JsonObject payload = new JsonObject();
		payload.addProperty("name", "Base");
		return new Invitation(id, InvitationType.SHARED_FOLDER, direction, "Host", "Friend", "", "Base",
			"minecraft:overworld", 60_000L, payload);
	}
}
