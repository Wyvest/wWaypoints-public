package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SharingEditAttributionTest {
	@Test void normalizedIncomingLabelDoesNotBecomeARecipientEdit() {
		var sender = new WaypointManager();
		var folder = sender.createEmptyFolder("Party Folder", 0xB15AE9);
		var point = sender.createWaypointWithId("attribution-normalized-label", BlockPos.ZERO,
			"Remote point", 0x55AAFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL);
		var composition = new com.wwaypoints.client.label.compose.LabelComposition();
		composition.text = new com.wwaypoints.client.label.compose.TextElement();
		folder.setLabelComposition(composition);
		point.setLabelType(Waypoint.LabelType.STYLIST);
		point.setLabelComposition(composition);
		sender.addMemberToFolder(folder, point);
		JsonObject wire = WaypointSharingCodec.snapshotFolder(sender, folder.getId());
		SharingEditAttribution.annotateLocalChanges(wire, "RemotePlayer");
		// A missing optional preset reference is normalized to explicit null by the local codec.
		for (var element : wire.getAsJsonArray("items")) element.getAsJsonObject().getAsJsonObject("label").remove("preset");
		var recipient = new WaypointManager();
		WaypointSharingCodec.replaceSharedFolder(recipient, null, wire);
		SharingEditAttribution.annotateLocalChanges(WaypointSharingCodec.snapshotFolder(recipient, folder.getId()), "LocalPlayer");
		assertEquals("RemotePlayer", SharingEditAttribution.get(folder.getId()).editor());
		assertEquals("RemotePlayer", SharingEditAttribution.get(point.getId()).editor());
		recipient.getById(point.getId()).getLabelComposition().text.scale = 2.5f;
		SharingEditAttribution.annotateLocalChanges(WaypointSharingCodec.snapshotFolder(recipient, folder.getId()), "LocalPlayer");
		assertEquals(new SharingEditAttribution.Attribution("LocalPlayer", "Changed Appearance"), SharingEditAttribution.get(point.getId()));
	}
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

		SharingEditAttribution.accept(JsonParser.parseString(remote.toString()).getAsJsonObject());
		JsonObject unchanged = payload(id, "Village", 0.4F);
		SharingEditAttribution.decorate(unchanged);
		SharingEditAttribution.annotateLocalChanges(unchanged, "LocalPlayer");

		assertEquals("RemotePlayer", SharingEditAttribution.get(id).editor());
		assertEquals("Moved Waypoint", SharingEditAttribution.get(id).action());
	}

	@Test
	void folderUploadPreservesUntouchedReceivedItemsWhenAnotherItemChanges() {
		WaypointManager sender = new WaypointManager();
		Waypoint folder = sender.createEmptyFolder("Party Folder", 0xB15AE9);
		Waypoint untouched = sender.createWaypointWithId("attribution-folder-untouched", BlockPos.ZERO,
			"Untouched", 0x55AAFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL);
		untouched.setColorHsv(116F, 0.4F, 1F);
		Waypoint edited = sender.createWaypointWithId("attribution-folder-edited", new BlockPos(1, 64, 2),
			"Before", 0x55AAFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL);
		sender.addMemberToFolder(folder, untouched);
		sender.addMemberToFolder(folder, edited);
		JsonObject sent = WaypointSharingCodec.snapshotFolder(sender, folder.getId());
		SharingEditAttribution.annotateLocalChanges(sent, "RemotePlayer");

		WaypointManager recipient = new WaypointManager();
		WaypointSharingCodec.replaceSharedFolder(recipient, null,
			JsonParser.parseString(sent.toString()).getAsJsonObject());
		recipient.getById(edited.getId()).setName("After");
		SharingEditAttribution.annotateLocalChanges(
			WaypointSharingCodec.snapshotFolder(recipient, folder.getId()), "LocalPlayer");

		assertEquals(new SharingEditAttribution.Attribution("RemotePlayer", "Created Waypoint"),
			SharingEditAttribution.get(untouched.getId()));
		assertEquals(new SharingEditAttribution.Attribution("LocalPlayer", "Changed Name"),
			SharingEditAttribution.get(edited.getId()));
	}

	@Test
	void actualChangesAfterReceivingDecimalsKeepTheCorrectActionAndEditor() {
		String id = "attribution-received-changes";
		JsonObject sent = payload(id, "Village", 0.4F);
		SharingEditAttribution.annotateLocalChanges(sent, "RemotePlayer");
		SharingEditAttribution.accept(JsonParser.parseString(sent.toString()).getAsJsonObject());

		JsonObject moved = payload(id, "Village", 0.4F);
		moved.getAsJsonArray("items").get(0).getAsJsonObject().getAsJsonArray("pos").set(0,
			new com.google.gson.JsonPrimitive(4));
		SharingEditAttribution.annotateLocalChanges(moved, "LocalPlayer");
		assertEquals(new SharingEditAttribution.Attribution("LocalPlayer", "Moved Waypoint"),
			SharingEditAttribution.get(id));

		SharingEditAttribution.accept(JsonParser.parseString(moved.toString()).getAsJsonObject());
		JsonObject recolored = moved.deepCopy();
		recolored.getAsJsonArray("items").get(0).getAsJsonObject().getAsJsonObject("color")
			.addProperty("h", Math.nextUp(0.4F));
		SharingEditAttribution.annotateLocalChanges(recolored, "NextEditor");
		assertEquals(new SharingEditAttribution.Attribution("NextEditor", "Changed Color"),
			SharingEditAttribution.get(id));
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

	@Test
	void malformedAttributionIsIgnoredWithoutStoppingLaterItems() {
		for (String malformed : new String[]{"{}", "[]", "[\"a\",\"b\"]", "null"}) {
			JsonObject remote = payload("attribution-malformed", "Village", 0.4F);
			JsonObject metadata = new JsonObject();
			metadata.add("editor", JsonParser.parseString(malformed));
			metadata.add("action", JsonParser.parseString(malformed));
			remote.getAsJsonArray("items").get(0).getAsJsonObject().add("sharingEdit", metadata);
			JsonObject valid = payload("attribution-after-malformed", "Mine", 0.4F).getAsJsonArray("items").get(0).getAsJsonObject();
			valid.add("sharingEdit", JsonParser.parseString("{\"editor\":\"RemotePlayer\",\"action\":\"Changed Name\"}"));
			remote.getAsJsonArray("items").add(valid);

			SharingEditAttribution.accept(remote);

			assertNull(SharingEditAttribution.get("attribution-malformed"), malformed);
			assertEquals(new SharingEditAttribution.Attribution("RemotePlayer", "Changed Name"),
				SharingEditAttribution.get("attribution-after-malformed"));
			SharingEditAttribution.remove(java.util.Set.of("attribution-malformed", "attribution-after-malformed"));
		}
	}

	@Test
	void aNumberIsNotAnEditorName() {
		String id = "attribution-numeric-editor";
		JsonObject remote = payload(id, "Village", 0.4F);
		remote.getAsJsonArray("items").get(0).getAsJsonObject()
			.add("sharingEdit", JsonParser.parseString("{\"editor\":1234,\"action\":\"Changed Name\"}"));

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
