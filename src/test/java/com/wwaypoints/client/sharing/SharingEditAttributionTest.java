package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SharingEditAttributionTest {
	@Test
	void recordsCreationAndClassifiesLaterChanges() {
		String id = "attribution-change-test";
		JsonObject created = payload(id, "Home", 0.2F);
		SharingEditAttribution.annotateLocalChanges(created, "Builder");
		assertEquals("Created Waypoint", SharingEditAttribution.get(id).action());

		JsonObject renamed = payload(id, "Base", 0.2F);
		SharingEditAttribution.decorate(renamed);
		SharingEditAttribution.annotateLocalChanges(renamed, "Friend");
		assertEquals("Friend", SharingEditAttribution.get(id).editor());
		assertEquals("Changed Name", SharingEditAttribution.get(id).action());

		JsonObject recolored = payload(id, "Base", 0.8F);
		SharingEditAttribution.decorate(recolored);
		SharingEditAttribution.annotateLocalChanges(recolored, "Builder");
		assertEquals("Changed Color", SharingEditAttribution.get(id).action());
	}

	@Test
	void acceptsRemoteAttributionAndPreservesItWithoutChanges() {
		String id = "attribution-remote-test";
		JsonObject remote = payload(id, "Village", 0.4F);
		JsonObject metadata = new JsonObject();
		metadata.addProperty("editor", "RemotePlayer");
		metadata.addProperty("action", "Moved Waypoint");
		remote.getAsJsonArray("items").get(0).getAsJsonObject().add("sharingEdit", metadata);

		SharingEditAttribution.accept(remote);
		JsonObject unchanged = payload(id, "Village", 0.4F);
		SharingEditAttribution.decorate(unchanged);
		SharingEditAttribution.annotateLocalChanges(unchanged, "LocalPlayer");

		assertEquals("RemotePlayer", SharingEditAttribution.get(id).editor());
		assertEquals("Moved Waypoint", SharingEditAttribution.get(id).action());
	}

	@Test
	void rejectsUntrustedRemoteAttributionText() {
		String id = "attribution-invalid-test";
		JsonObject remote = payload(id, "Village", 0.4F);
		JsonObject metadata = new JsonObject();
		metadata.addProperty("editor", "This username is far too long");
		metadata.addProperty("action", "Arbitrary server text");
		remote.getAsJsonArray("items").get(0).getAsJsonObject().add("sharingEdit", metadata);

		SharingEditAttribution.accept(remote);

		assertNull(SharingEditAttribution.get(id));
	}

	private static JsonObject payload(String id, String name, float hue) {
		JsonObject item = new JsonObject();
		item.addProperty("id", id);
		item.addProperty("type", "waypoint");
		item.addProperty("name", name);
		JsonArray position = new JsonArray();
		position.add(1); position.add(2); position.add(3);
		item.add("pos", position);
		JsonObject color = new JsonObject();
		color.addProperty("h", hue); color.addProperty("s", 1); color.addProperty("v", 1);
		item.add("color", color);
		JsonObject payload = new JsonObject();
		JsonArray items = new JsonArray();
		items.add(item);
		payload.add("items", items);
		return payload;
	}
}
