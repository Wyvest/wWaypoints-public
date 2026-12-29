package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Drives the real waypoint manager, snapshots and merge through the order PartySyncService uses. */
class PartyUnsentEditsTest {
	private static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether";
	private final WaypointManager manager = new WaypointManager();
	private final PartyDimensionSnapshots snapshots = new PartyDimensionSnapshots();
	private final PartyEditRebase edits = new PartyEditRebase();
	private final PartyUnsentEdits unsent = new PartyUnsentEdits();
	private final JsonObject base;

	PartyUnsentEditsTest() {
		Waypoint folder = manager.createWaypointWithId("folder", BlockPos.ZERO, "Party Folder", 0xB15AE9,
			"minecraft:grass_block", false, Waypoint.Type.FOLDER);
		manager.addMemberToFolder(folder, manager.createWaypointWithId("waypoint", BlockPos.ZERO, "Original", 0x55AAFF,
			"minecraft:grass_block", false, Waypoint.Type.NORMAL));
		base = local();
		edits.acknowledged("party", 1, base);
	}

	@Test void aSecondEditDuringAnUploadSurvivesADimensionSwitch() {
		rename("First");
		JsonObject sent = local();
		edits.sending(sent);
		rename("Second");
		remember(OVERWORLD);
		edits.clear();

		var view = snapshots.restoreView(OVERWORLD, null);
		edits.restore(view.edits());
		assertEquals("Second", name(edits.rebase("party", 1, view.payload(), SharingWireJson.copy(sent))),
			"The backend returning the first name is this player's own upload");
		assertEquals("First", name(PartyEditRebase.merge(base, view.payload(), sent)),
			"Without the remembered upload the second name loses");
	}

	@Test void anEditCutOffByADisconnectReturnsWithTheSameParty() {
		rename("Unsent");
		disconnect("account");
		var view = unsent.restore("account", party("party", 1, "hoplite.gg", true), OVERWORLD, snapshots);
		assertNotNull(view);
		WaypointManager rejoined = new WaypointManager();
		assertEquals("folder", WaypointSharingCodec.replaceSharedFolder(rejoined, null, view.payload()));
		assertEquals("Unsent", rejoined.getById("waypoint").getName());
		edits.restore(view.edits());
		JsonObject remote = SharingWireJson.copy(base);
		item(remote).addProperty("icon", "minecraft:diamond");
		JsonObject merged = edits.rebase("party", 1, view.payload(), remote);
		assertEquals("Unsent", name(merged));
		assertEquals("minecraft:diamond", item(merged).get("icon").getAsString(), "A friend's change meanwhile is kept");
		item(remote).addProperty("name", "Friend");
		JsonObject conflict = edits.rebase("party", 1, view.payload(), remote);
		assertEquals("Friend", name(conflict == null ? remote : conflict));
		assertNull(restoreAgain(), "Edits return once");
	}

	@Test void editsWaitingInAnotherDimensionReturnThereAndNotHere() {
		rename("Overworld edit");
		disconnect("account");
		assertNull(unsent.restore("account", party("party", 1, "hoplite.gg", true), NETHER, snapshots));
		assertNull(snapshots.restoreView(NETHER, base).edits());
		assertEquals("Overworld edit", name(snapshots.restoreView(OVERWORLD, base).payload()));
	}

	@Test void nothingReturnsForAnotherAccountPartyNetworkContextOrAViewer() {
		var same = party("party", 1, "hoplite.gg", true);
		assertDiscarded("other-account", same);
		assertDiscarded("", same);
		assertDiscarded("account", party("other-party", 1, "hoplite.gg", true));
		assertDiscarded("account", party("party", 2, "hoplite.gg", true));
		assertDiscarded("account", party("party", 1, "example.org", true));
		assertDiscarded("account", party("party", 1, "hoplite.gg", false));
		rename("Unsent");
		disconnect("");
		assertNull(unsent.restore("", same, OVERWORLD, snapshots), "An unverified player leaves nothing behind");
		disconnect("account");
		unsent.clear();
		assertNull(unsent.restore("account", same, OVERWORLD, snapshots), "Leaving the party retires its edits");
	}

	@Test void aFolderWithNothingUnsentIsReadFromTheBackendAsBefore() {
		disconnect("account");
		assertNull(restoreAgain());
		assertNull(snapshots.restoreView(OVERWORLD, null).payload());
	}

	private void assertDiscarded(String account, SharingApiClient.WaypointParty party) {
		rename("Unsent");
		disconnect("account");
		assertNull(unsent.restore(account, party, OVERWORLD, snapshots));
		assertNull(snapshots.restoreView(OVERWORLD, null).payload(), "Nothing may reach the snapshots either");
		assertNull(restoreAgain(), "A mismatch discards the edits for good");
	}

	private PartyDimensionSnapshots.View restoreAgain() {
		return unsent.restore("account", party("party", 1, "hoplite.gg", true), OVERWORLD, snapshots);
	}

	private void disconnect(String account) {
		remember(OVERWORLD);
		unsent.keep(account, party("party", 1, "hoplite.gg", true), snapshots);
		snapshots.clear();
	}

	private void remember(String dimension) {
		snapshots.remember(dimension, local(), 1, 5, WaypointSharingCodec.hash(base), edits.checkpoint());
	}

	private JsonObject local() { return WaypointSharingCodec.snapshotFolder(manager, "folder"); }
	private void rename(String name) { manager.getById("waypoint").setName(name); }
	private static String name(JsonObject snapshot) { return item(snapshot).get("name").getAsString(); }

	private static JsonObject item(JsonObject snapshot) {
		for (var entry : snapshot.getAsJsonArray("items"))
			if ("waypoint".equals(entry.getAsJsonObject().get("id").getAsString())) return entry.getAsJsonObject();
		throw new AssertionError("Missing waypoint");
	}

	private static SharingApiClient.WaypointParty party(String id, long epoch, String server, boolean canEdit) {
		JsonObject value = new JsonObject();
		value.addProperty("party_id", id);
		value.addProperty("server_key", server);
		value.addProperty("context_epoch", epoch);
		value.addProperty("can_edit", canEdit);
		return SharingApiClient.parseParty(value);
	}
}
