package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class PartyDimensionSnapshotsTest {
	@Test
	void newDimensionGetsOnlyFolderShellAndReturningRestoresItsOwnWaypoints() {
		PartyDimensionSnapshots snapshots = new PartyDimensionSnapshots();
		JsonObject overworld = payload("folder", "overworld-waypoint");
		snapshots.remember("minecraft:overworld", overworld);

		JsonObject nether = snapshots.restore("minecraft:the_nether", overworld);
		assertEquals(1, nether.getAsJsonArray("items").size());
		assertEquals(0, nether.getAsJsonArray("items").get(0).getAsJsonObject().getAsJsonArray("members").size());

		JsonObject restored = snapshots.restore("minecraft:overworld", nether);
		assertEquals(2, restored.getAsJsonArray("items").size());
		assertEquals("overworld-waypoint", restored.getAsJsonArray("items").get(1).getAsJsonObject().get("id").getAsString());
		assertNotSame(overworld, restored);
	}

	private static JsonObject payload(String folderId, String waypointId) {
		JsonObject folder = new JsonObject();
		folder.addProperty("id", folderId);
		folder.addProperty("type", "folder");
		JsonArray members = new JsonArray();
		members.add(waypointId);
		folder.add("members", members);
		JsonObject waypoint = new JsonObject();
		waypoint.addProperty("id", waypointId);
		waypoint.addProperty("type", "normal");
		JsonArray items = new JsonArray();
		items.add(folder);
		items.add(waypoint);
		JsonObject payload = new JsonObject();
		payload.add("items", items);
		return payload;
	}
}
