package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PartyPermissionsTest {
	@Test
	void legacyPartyResponsesRemainEditableButExplicitHostEntitlementLocksTheFolder() {
		JsonObject response = new JsonObject();
		assertTrue(SharingApiClient.parseParty(response).canEdit());
		assertTrue(SharingApiClient.parseParty(response).ownerWwaypointsUser());
		assertTrue(SharingApiClient.parseParty(response).ownerPaid());
		response.addProperty("owned", true);
		assertTrue(SharingApiClient.parseParty(response).canEdit());
		response.addProperty("owner_paid", false);
		response.addProperty("can_edit", false);
		assertFalse(SharingApiClient.parseParty(response).ownerPaid());
		assertFalse(SharingApiClient.parseParty(response).canEdit());
	}

	@Test
	void parsesVanillaPartyHost() {
		JsonObject response = new JsonObject();
		response.addProperty("owner_wwaypoints_user", false);
		assertFalse(SharingApiClient.parseParty(response).ownerWwaypointsUser());
	}

	@Test
	void parsesPerMemberPatreonAccess() {
		JsonObject response = new JsonObject();
		JsonObject paid = new JsonObject();
		paid.addProperty("PaidFriend", true);
		paid.addProperty("FreeFriend", false);
		response.add("member_paid", paid);
		var party = SharingApiClient.parseParty(response);
		assertTrue(party.memberPaid().get("PaidFriend"));
		assertFalse(party.memberPaid().get("FreeFriend"));
	}

	@Test
	void parsesOwnerAndMemberConnectionState() {
		JsonObject response = new JsonObject();
		response.addProperty("owner_connected", false);
		JsonObject connected = new JsonObject();
		connected.addProperty("OnlineFriend", true);
		connected.addProperty("OfflineFriend", false);
		response.add("member_connected", connected);
		var party = SharingApiClient.parseParty(response);
		assertFalse(party.ownerConnected());
		assertTrue(party.memberConnected().get("OnlineFriend"));
		assertFalse(party.memberConnected().get("OfflineFriend"));
	}
}
