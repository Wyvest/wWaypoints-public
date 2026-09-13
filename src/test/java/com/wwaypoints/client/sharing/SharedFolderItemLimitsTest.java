package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharedFolderItemLimitsTest {
	@Test void creationAndUpdatesRespectTheBoundary() {
		assertFalse(SharedFolderItemLimits.canCreate(0));
		assertTrue(SharedFolderItemLimits.canCreate(100));
		assertFalse(SharedFolderItemLimits.canCreate(101));
		assertTrue(SharedFolderItemLimits.canUpdate(50, 100));
		assertFalse(SharedFolderItemLimits.canUpdate(100, 101));
		assertFalse(SharedFolderItemLimits.canUpdate(100, 0));
	}

	@Test void existingOversizedFoldersCanShrinkButCannotGrowOrRewriteAtTheSameSize() {
		assertTrue(SharedFolderItemLimits.canUpdate(500, 499));
		assertTrue(SharedFolderItemLimits.canUpdate(101, 100));
		assertFalse(SharedFolderItemLimits.canUpdate(101, 101));
		assertFalse(SharedFolderItemLimits.canUpdate(101, 102));
		assertFalse(SharedFolderItemLimits.canUpdate(0, 101));
	}

	@Test void sharedRootAndNestedFoldersEachCountAsItems() {
		var manager = new WaypointManager();
		var root = manager.createEmptyFolder("Root", 0);
		var nested = manager.createEmptyFolder("Nested", 0);
		manager.addMemberToFolder(root, nested);
		assertEquals(2, SharedFolderItemLimits.count(WaypointSharingCodec.snapshotFolder(manager, root.getId())));
	}

	@Test void clumpBlocksDoNotChangeExistingItemCountingSemantics() {
		JsonObject snapshot = snapshot(1);
		JsonArray blocks = new JsonArray();
		for (int i = 0; i < 101; i++) blocks.add(new JsonObject());
		snapshot.getAsJsonArray("items").get(0).getAsJsonObject().add("blocks", blocks);
		assertEquals(1, SharedFolderItemLimits.count(snapshot));
	}

	@Test void acceptedShrinkChangesTheBaselineAndLifecycleResetDiscardsIt() {
		var limits = new SharedFolderItemLimits();
		limits.observe("folder", snapshot(150));
		assertTrue(limits.canPublish("folder", snapshot(149)));
		limits.accepted("folder", snapshot(149));
		assertFalse(limits.canPublish("folder", snapshot(149)));
		assertTrue(limits.firstRejection("folder"));
		assertFalse(limits.firstRejection("folder"));
		limits.clear();
		assertFalse(limits.canPublish("folder", snapshot(148)));
		assertTrue(limits.firstRejection("folder"));
	}

	private static JsonObject snapshot(int count) {
		JsonObject snapshot = new JsonObject();
		JsonArray items = new JsonArray();
		for (int i = 0; i < count; i++) items.add(new JsonObject());
		snapshot.add("items", items);
		return snapshot;
	}
}
