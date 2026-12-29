package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.WaypointStorageV10Reader;
import org.junit.jupiter.api.Test;
import java.util.LinkedHashSet;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class PartyEditRebaseTest {
	@Test void wireEquivalentFloatSnapshotsDoNotCreatePhantomEdits() {
		JsonObject local = hsvSnapshot(), base = JsonParser.parseString(local.toString()).getAsJsonObject();
		JsonObject remote = base.deepCopy();
		add(remote, "new-remote");
		var edits = new PartyEditRebase();
		edits.acknowledged("party", 1, base);
		assertNull(edits.rebase("party", 1, local, remote), "Float widening must not republish an untouched recipient snapshot");
	}

	@Test void genuineLocalColorEditSurvivesAnUnrelatedRemoteWireRevision() {
		JsonObject base = hsvSnapshot(), local = base.deepCopy();
		JsonObject remote = JsonParser.parseString(base.toString()).getAsJsonObject();
		add(remote, "new-remote");
		item(local, "waypoint").getAsJsonObject("color").addProperty("h", 217.21154f);
		JsonObject expected = JsonParser.parseString(local.toString()).getAsJsonObject();
		JsonObject merged = PartyEditRebase.merge(base, local, remote);
		assertEquals(item(expected, "waypoint").getAsJsonObject("color").toString(), item(merged, "waypoint").getAsJsonObject("color").toString());
		assertNotNull(item(merged, "new-remote"));
		item(remote, "waypoint").getAsJsonObject("color").addProperty("h", 10.5);
		assertEquals(10.5, item(PartyEditRebase.merge(base, local, remote), "waypoint").getAsJsonObject("color").get("h").getAsDouble(), "A genuine competing remote hue still wins");
	}

	private static JsonObject hsvSnapshot() {
		JsonObject result = snapshot("waypoint"), color = new JsonObject();
		color.addProperty("h", 204.70587f); color.addProperty("s", 0.64321f); color.addProperty("v", 0.93333f);
		item(result, "waypoint").add("color", color);
		return result;
	}

	@Test
	void simultaneousDistinctCreationsSurviveRepeatedRevisionConflicts() {
		var edits = new PartyEditRebase();
		JsonObject base = snapshot("existing"), local = base.deepCopy(), remote = base.deepCopy();
		edits.acknowledged("party", 1, base);
		for (int i = 0; i < 6; i++) { add(local, "a" + i); add(remote, "b" + i); }
		JsonObject merged = edits.rebase("party", 1, local, remote);
		assertNotNull(merged);
		for (int i = 0; i < 6; i++) { assertNotNull(item(merged, "a" + i)); assertNotNull(item(merged, "b" + i)); }
		assertEquals(13, item(merged, "root").getAsJsonArray("members").size());
		assertEquals(8, remote.getAsJsonArray("items").size(), "Inputs stay immutable");
		edits.acknowledged("party", 1, remote);
		JsonObject nextRemote = remote.deepCopy();
		add(nextRemote, "b6");
		JsonObject retry = edits.rebase("party", 1, merged, nextRemote);
		assertEquals(15, retry.getAsJsonArray("items").size());
		edits.acknowledged("party", 1, retry);
		assertNull(edits.rebase("party", 1, retry, retry));
	}

	@Test
	void acknowledgingInflightPayloadDoesNotAcknowledgeEditsQueuedAfterIt() {
		var edits = new PartyEditRebase();
		JsonObject sent = snapshot("sent-before-ack"), queued = sent.deepCopy(), remote = sent.deepCopy();
		add(queued, "queued-after-send");
		edits.acknowledged("party", 1, sent);
		add(remote, "other-client");
		JsonObject merged = edits.rebase("party", 1, queued, remote);
		assertNotNull(item(merged, "sent-before-ack"));
		assertNotNull(item(merged, "queued-after-send"));
		assertNotNull(item(merged, "other-client"));
	}

	@Test
	void anUploadWhoseAnswerNeverArrivedIsNotACompetingEdit() {
		var edits = new PartyEditRebase();
		JsonObject base = snapshot("waypoint", "friend"), sent = base.deepCopy();
		item(sent, "waypoint").addProperty("name", "First");
		add(sent, "added"); remove(sent, "friend");
		JsonObject local = sent.deepCopy(), remote = sent.deepCopy();
		item(local, "waypoint").addProperty("name", "Second");
		item(local, "added").addProperty("name", "Renamed after sending");
		add(remote, "from-friend");
		edits.acknowledged("party", 1, base);
		edits.sending(sent);
		JsonObject merged = edits.rebase("party", 1, local, remote);
		assertEquals("Second", item(merged, "waypoint").get("name").getAsString());
		assertEquals("Renamed after sending", item(merged, "added").get("name").getAsString());
		assertNotNull(item(merged, "from-friend"));
		assertNull(item(merged, "friend"));
		item(remote, "waypoint").addProperty("name", "Friend");
		assertEquals("Friend", item(edits.rebase("party", 1, local, remote), "waypoint").get("name").getAsString(),
			"A friend's later edit of the same field still wins");
		assertEquals("Second", item(edits.rebase("party", 1, local, base), "waypoint").get("name").getAsString(),
			"An upload that never arrived changes nothing");
	}

	@Test
	void ownUploadIsRecognisedAfterMovesAndAcrossARetry() {
		var edits = new PartyEditRebase();
		JsonObject base = snapshot("left", "right", "waypoint");
		folder(item(base, "left")); folder(item(base, "right"));
		JsonObject first = base.deepCopy(), second = base.deepCopy();
		move(first, "waypoint", "left"); move(second, "waypoint", "right");
		edits.acknowledged("party", 1, base);
		edits.sending(first);
		edits.sending(second);
		JsonObject merged = edits.rebase("party", 1, second, first);
		assertEquals(Set.of("waypoint"), members(merged, "right"));
		assertEquals(Set.of(), members(merged, "left"));
	}

	@Test
	void refusedAndAcknowledgedUploadsStopCountingAsOwn() {
		var edits = new PartyEditRebase();
		JsonObject base = snapshot("waypoint"), sent = base.deepCopy(), local = base.deepCopy();
		item(sent, "waypoint").addProperty("name", "First");
		item(local, "waypoint").addProperty("name", "Second");
		edits.acknowledged("party", 1, base);
		edits.sending(sent);
		edits.refused();
		assertNull(edits.rebase("party", 1, local, sent), "The same name from a friend is a real conflict");
		edits.sending(sent);
		assertEquals(1, edits.checkpoint().sent().size());
		edits.acknowledged("party", 1, sent);
		assertTrue(edits.checkpoint().sent().isEmpty());
	}

	@Test
	void remoteContainerDeletionDoesNotLeakLocallyAddedChildrenIntoRoot() {
		JsonObject base = snapshot("folder");
		folder(item(base, "folder"));
		JsonObject local = base.deepCopy(), remote = base.deepCopy();
		add(local, "child"); move(local, "child", "folder");
		remove(remote, "folder");
		JsonObject merged = PartyEditRebase.merge(base, local, remote);
		assertEquals(1, merged.getAsJsonArray("items").size());
		assertEquals(Set.of(), members(merged, "root"));
	}

	@Test
	void differentFieldsCombineWhileSameFieldUsesRemoteValue() {
		JsonObject base = snapshot("waypoint"), local = base.deepCopy(), remote = base.deepCopy();
		item(local, "waypoint").addProperty("name", "Local rename");
		item(remote, "waypoint").addProperty("icon", "minecraft:diamond");
		JsonObject merged = PartyEditRebase.merge(base, local, remote);
		assertEquals("Local rename", item(merged, "waypoint").get("name").getAsString());
		assertEquals("minecraft:diamond", item(merged, "waypoint").get("icon").getAsString());
		item(remote, "waypoint").addProperty("name", "Remote rename");
		assertEquals("Remote rename", item(PartyEditRebase.merge(base, local, remote), "waypoint").get("name").getAsString());
	}

	@Test
	void independentNewOptionalPropertiesAreNotTreatedAsOneConflictingField() {
		JsonObject base = snapshot("waypoint"), local = base.deepCopy(), remote = base.deepCopy();
		item(local, "waypoint").add("properties", JsonParser.parseString("{\"fillOpacity\":50}"));
		item(remote, "waypoint").add("properties", JsonParser.parseString("{\"renderThroughWalls\":false}"));
		JsonObject properties = item(PartyEditRebase.merge(base, local, remote), "waypoint").getAsJsonObject("properties");
		assertEquals(50, properties.get("fillOpacity").getAsInt());
		assertFalse(properties.get("renderThroughWalls").getAsBoolean());
	}

	@Test
	void independentDeletesAndAddsSurviveButRemoteDeletedItemIsNotResurrected() {
		JsonObject base = snapshot("delete-local", "delete-remote"), local = base.deepCopy(), remote = base.deepCopy();
		remove(local, "delete-local");
		item(local, "delete-remote").addProperty("name", "Unsent rename");
		remove(remote, "delete-remote");
		add(remote, "new-remote");
		JsonObject merged = PartyEditRebase.merge(base, local, remote);
		assertNull(item(merged, "delete-local"));
		assertNull(item(merged, "delete-remote"));
		assertNotNull(item(merged, "new-remote"));
		assertEquals(Set.of("new-remote"), members(merged, "root"));
	}

	@Test
	void competingMovesKeepOneRemoteParentAndOtherNewChildren() {
		JsonObject base = snapshot("left", "right", "waypoint");
		folder(item(base, "left")); folder(item(base, "right"));
		JsonObject local = base.deepCopy(), remote = base.deepCopy();
		move(local, "waypoint", "left"); move(remote, "waypoint", "right");
		add(local, "new-local"); move(local, "new-local", "left");
		JsonObject merged = PartyEditRebase.merge(base, local, remote);
		assertEquals(Set.of("new-local"), members(merged, "left"));
		assertEquals(Set.of("waypoint"), members(merged, "right"));
		assertEquals(Set.of("left", "right"), members(merged, "root"));
	}

	@Test
	void independentClumpBlockPositionsCombine() {
		JsonObject base = snapshot("clump");
		item(base, "clump").addProperty("type", "clump");
		item(base, "clump").add("blocks", new JsonArray());
		JsonObject local = base.deepCopy(), remote = base.deepCopy();
		item(local, "clump").getAsJsonArray("blocks").add(JsonParser.parseString("{\"pos\":[1,2,3],\"color\":1}"));
		item(remote, "clump").getAsJsonArray("blocks").add(JsonParser.parseString("{\"pos\":[4,5,6],\"color\":2}"));
		assertEquals(2, item(PartyEditRebase.merge(base, local, remote), "clump").getAsJsonArray("blocks").size());
	}

	@Test
	void compactClumpsMergeIndependentPositionEditsWithoutChangingInputs() {
		JsonObject base = clumpSnapshot(), local = base.deepCopy(), remote = base.deepCopy();
		block(local, 0).addProperty("color", 2);
		block(remote, 3).addProperty("color", 3);
		WaypointSharingCodec.compactSnapshot(base);
		WaypointSharingCodec.compactSnapshot(local);
		WaypointSharingCodec.compactSnapshot(remote);
		JsonObject originalBase = base.deepCopy(), originalLocal = local.deepCopy(), originalRemote = remote.deepCopy();
		JsonObject merged = PartyEditRebase.merge(base, local, remote);
		assertEquals(11, merged.get("format").getAsInt());
		assertTrue(item(merged, "clump").has("cuboids"));
		assertEquals(2, block(merged, 0).get("color").getAsInt());
		assertEquals(1, block(merged, 1).get("color").getAsInt());
		assertEquals(3, block(merged, 3).get("color").getAsInt());
		assertEquals(originalBase, base);
		assertEquals(originalLocal, local);
		assertEquals(originalRemote, remote);
	}

	@Test
	void mixedLegacyAndCompactSnapshotsMergeByPositionAndReturnCompact() {
		JsonObject base = clumpSnapshot(), local = base.deepCopy(), remote = base.deepCopy();
		block(local, 0).addProperty("color", 2);
		block(remote, 3).addProperty("color", 3);
		WaypointSharingCodec.compactSnapshot(local);
		JsonObject merged = PartyEditRebase.merge(base, local, remote);
		assertEquals(11, merged.get("format").getAsInt());
		assertEquals(2, block(merged, 0).get("color").getAsInt());
		assertEquals(3, block(merged, 3).get("color").getAsInt());
		assertEquals(10, remote.get("format").getAsInt());
	}

	@Test
	void malformedCompactRebaseCannotChangeAcknowledgedBaseline() {
		var edits = new PartyEditRebase();
		JsonObject base = clumpSnapshot(), local = base.deepCopy(), malformed = base.deepCopy();
		block(local, 0).addProperty("color", 2);
		WaypointSharingCodec.compactSnapshot(base);
		WaypointSharingCodec.compactSnapshot(malformed);
		edits.acknowledged("party", 1, base);
		JsonObject before = edits.checkpoint().payload();
		item(malformed, "clump").getAsJsonArray("cuboids").get(0).getAsJsonObject()
			.add("b", JsonParser.parseString("[30000000,30000000,30000000]"));
		assertThrows(IllegalArgumentException.class, () -> edits.rebase("party", 1, local, malformed));
		assertEquals(before, edits.checkpoint().payload());
		assertEquals(2, block(edits.rebase("party", 1, local, base), 0).get("color").getAsInt());
		malformed.addProperty("format", 12);
		assertThrows(IllegalArgumentException.class, () -> edits.rebase("party", 1, local, malformed));
		assertEquals(before, edits.checkpoint().payload());
	}

	private static JsonObject clumpSnapshot() {
		JsonObject result = snapshot("clump");
		result.addProperty("format", 10);
		JsonObject clump = item(result, "clump");
		clump.addProperty("type", "clump");
		JsonArray blocks = new JsonArray();
		for (int x = 0; x < 4; x++) blocks.add(JsonParser.parseString("{\"pos\":[" + x + ",2,3],\"color\":1}"));
		clump.add("blocks", blocks);
		return result;
	}

	private static JsonObject block(JsonObject snapshot, int x) {
		JsonObject clump = item(snapshot, "clump");
		JsonArray blocks = clump.getAsJsonArray("blocks");
		if (clump.has("cuboids")) {
			JsonObject expanded = new JsonObject();
			expanded.add("items", WaypointStorageV10Reader.expandedItems(snapshot));
			blocks = item(expanded, "clump").getAsJsonArray("blocks");
		}
		for (var block : blocks) if (block.getAsJsonObject().getAsJsonArray("pos").get(0).getAsInt() == x)
			return block.getAsJsonObject();
		throw new AssertionError("Missing clump position " + x);
	}

	@Test
	void baselinesCannotCrossPartyContextOrLifecycleBoundaries() {
		var edits = new PartyEditRebase();
		JsonObject base = snapshot(), local = snapshot("new");
		edits.acknowledged("old-party", 1, base);
		assertNull(edits.rebase("new-party", 1, local, base));
		assertNull(edits.rebase("old-party", 2, local, base));
		edits.clear();
		assertNull(edits.rebase("old-party", 1, local, base));
	}

	private static JsonObject snapshot(String... ids) {
		JsonObject root = JsonParser.parseString("{\"items\":[{\"id\":\"root\",\"type\":\"folder\",\"members\":[]}]}").getAsJsonObject();
		for (String id : ids) add(root, id);
		return root;
	}
	private static void add(JsonObject snapshot, String id) {
		JsonObject item = new JsonObject();
		item.addProperty("id", id); item.addProperty("type", "waypoint"); item.addProperty("name", id);
		snapshot.getAsJsonArray("items").add(item);
		item(snapshot, "root").getAsJsonArray("members").add(id);
	}
	private static JsonObject item(JsonObject snapshot, String id) {
		for (var entry : snapshot.getAsJsonArray("items")) if (id.equals(entry.getAsJsonObject().get("id").getAsString())) return entry.getAsJsonObject();
		return null;
	}
	private static void remove(JsonObject snapshot, String id) {
		JsonObject removed = item(snapshot, id);
		snapshot.getAsJsonArray("items").remove(removed);
		move(snapshot, id, null);
	}
	private static void folder(JsonObject item) { item.addProperty("type", "folder"); item.add("members", new JsonArray()); }
	private static void move(JsonObject snapshot, String id, String parent) {
		for (var entry : snapshot.getAsJsonArray("items")) {
			JsonObject item = entry.getAsJsonObject();
			if (item.has("members")) item.getAsJsonArray("members").remove(new com.google.gson.JsonPrimitive(id));
		}
		if (parent != null) item(snapshot, parent).getAsJsonArray("members").add(id);
	}
	private static Set<String> members(JsonObject snapshot, String id) {
		Set<String> result = new LinkedHashSet<>();
		for (var member : item(snapshot, id).getAsJsonArray("members")) result.add(member.getAsString());
		return result;
	}
}
