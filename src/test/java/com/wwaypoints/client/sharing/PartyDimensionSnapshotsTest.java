package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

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

	@Test
	void eachDimensionRestoresItsOwnRevisionAndUnacknowledgedEdits() {
		PartyDimensionSnapshots snapshots = new PartyDimensionSnapshots();
		PartyEditRebase edits = new PartyEditRebase();
		JsonObject acknowledged = payload("folder", "overworld-waypoint");
		edits.acknowledged("party", 1, acknowledged);
		JsonObject pendingOverworld = acknowledged.deepCopy();
		add(pendingOverworld, "pending-overworld");
		snapshots.remember("minecraft:overworld", pendingOverworld, 1, 41, "acknowledged-hash", edits.checkpoint());

		var nether = snapshots.restoreView("minecraft:the_nether", acknowledged);
		assertEquals(0, nether.revision());
		assertNull(nether.edits());
		assertEquals(1, nether.payload().getAsJsonArray("items").size());
		// A new dimension starts from an empty baseline, then rebases only its own
		// edits against the first authoritative read before anything is uploaded.
		edits.acknowledged("party", 1, nether.payload());
		JsonObject pendingNether = nether.payload().deepCopy();
		add(pendingNether, "pending-nether");
		JsonObject remoteNether = payload("folder", "remote-nether");
		JsonObject combinedNether = edits.rebase("party", 1, pendingNether, remoteNether);
		assertNotNull(combinedNether);
		assertEquals(3, combinedNether.getAsJsonArray("items").size());

		var overworld = snapshots.restoreView("minecraft:overworld", combinedNether);
		assertEquals(41, overworld.revision());
		assertEquals(1, overworld.contextEpoch());
		assertEquals("acknowledged-hash", overworld.hash());
		edits.restore(overworld.edits());
		JsonObject remoteOverworld = acknowledged.deepCopy();
		add(remoteOverworld, "remote-overworld");
		JsonObject combinedOverworld = edits.rebase("party", 1, overworld.payload(), remoteOverworld);
		assertNotNull(combinedOverworld);
		assertEquals(4, combinedOverworld.getAsJsonArray("items").size());
		org.junit.jupiter.api.Assertions.assertFalse(combinedOverworld.toString().contains("nether"));
		snapshots.clear();
		assertNull(snapshots.restoreView("minecraft:overworld", combinedNether).edits());
		assertEquals(0, snapshots.restoreView("minecraft:overworld", combinedNether).revision());
	}

	private static void add(JsonObject snapshot, String id) {
		JsonObject waypoint = new JsonObject();
		waypoint.addProperty("id", id);
		waypoint.addProperty("type", "waypoint");
		snapshot.getAsJsonArray("items").add(waypoint);
		snapshot.getAsJsonArray("items").get(0).getAsJsonObject().getAsJsonArray("members").add(id);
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
