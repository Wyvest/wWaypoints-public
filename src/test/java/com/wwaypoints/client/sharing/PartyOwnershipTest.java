package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyOwnershipTest {
	@Test
	void backendCoordinatorIsNotPresentedAsLogicalPartyLeader() {
		JsonObject response = new JsonObject();
		response.addProperty("owner", "ActualLeader");
		response.addProperty("owned", true);
		var party = SharingApiClient.parseParty(response);

		assertFalse(PartySyncService.Info.logicalOwner(party, "FolderCoordinator"));
		assertTrue(PartySyncService.Info.logicalOwner(party, "actualleader"));
	}

	@Test
	void backendOwnershipIsStillRequired() {
		JsonObject response = new JsonObject();
		response.addProperty("owner", "ActualLeader");
		response.addProperty("owned", false);

		assertFalse(PartySyncService.Info.logicalOwner(SharingApiClient.parseParty(response), "ActualLeader"));
	}
}
