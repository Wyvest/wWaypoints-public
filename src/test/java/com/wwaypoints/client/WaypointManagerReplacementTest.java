package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WaypointManagerReplacementTest {
	@Test
	void staleDeletionAfterAReloadCannotStripLiveMembershipOrClumpContents() {
		WaypointManager manager = new WaypointManager();
		var old = List.of(folder(), group(), clump());
		manager.replaceAll(old, Map.of());
		var contents = new ClumpData("c");
		contents.putMember(new ClumpData.Member(BlockPos.ZERO, "Home", 0xFFFFFF, "minecraft:stone"));
		var groupData = new GroupData("g");
		groupData.addMember("c");
		var folderData = new FolderData("f");
		folderData.addMember("g");
		var live = List.of(folder(), group(), clump());
		manager.replaceAll(live, Map.of("c", contents), Map.of("g", groupData), Map.of("f", folderData));

		old.forEach(manager::removeWaypoint);

		assertEquals(live, manager.getWaypoints());
		assertSame(contents, manager.getClumpData("c"));
		assertEquals("g", manager.getGroupIdForWaypoint("c"));
		assertEquals("f", manager.getFolderIdForWaypoint("g"));
		assertEquals(List.of("c"), manager.getGroupData("g").getMemberIds());
		assertEquals(List.of("g"), manager.getFolderData("f").getMemberIds());

		manager.removeWaypoint(live.get(2));
		assertNull(manager.getClumpData("c"));
		assertNull(manager.getGroupData("g"));
		assertNull(manager.getFolderIdForWaypoint("c"));
		assertTrue(manager.getFolderData("f").getMemberIds().isEmpty());
	}

	@Test
	void invalidAndOrphanedGroupsCannotOverrideValidParents() {
		var manager = new WaypointManager();
		var leaf = waypoint("leaf", Waypoint.Type.NORMAL);
		var parent = new FolderData("f");
		parent.addMember("g");
		parent.addMember("leaf");
		var child = new GroupData("g");
		child.addMember("g");
		child.addMember("f");
		child.addMember("missing");
		var orphan = new GroupData("gone");
		orphan.addMember("leaf");

		manager.replaceAll(List.of(folder(), group(), leaf), Map.of(), Map.of("g", child, "gone", orphan), Map.of("f", parent));

		assertEquals(List.of("g", "leaf"), manager.getFolderData("f").getMemberIds());
		assertTrue(manager.getGroupData("g").getMemberIds().isEmpty());
		assertNull(manager.getGroupData("gone"));
		assertNull(manager.getGroupIdForWaypoint("g"));
		assertNull(manager.getGroupIdForWaypoint("f"));
		assertNull(manager.getGroupIdForWaypoint("leaf"));
	}

	@Test
	void deletionDoesNotMoveADeletedGroupMemberToTheParentFolder() {
		var manager = new WaypointManager();
		var leaf = waypoint("leaf", Waypoint.Type.NORMAL);
		var other = waypoint("other", Waypoint.Type.NORMAL);
		var parent = new FolderData("f");
		parent.addMember("g");
		var group = new GroupData("g");
		group.addMember("leaf");
		group.addMember("other");
		manager.replaceAll(List.of(folder(), group(), leaf, other), Map.of(), Map.of("g", group), Map.of("f", parent));

		manager.removeWaypoint(leaf);

		assertEquals(List.of("g"), parent.getMemberIds());
		assertNull(manager.getFolderIdForWaypoint("leaf"));
		assertEquals(List.of("other"), group.getMemberIds());
		assertEquals("g", manager.getGroupIdForWaypoint("other"));
		// Normal ungrouping still moves the remaining member to the parent.
		manager.removeWaypointFromGroup("other");
		assertEquals(List.of("other"), parent.getMemberIds());
		assertEquals("f", manager.getFolderIdForWaypoint("other"));
	}

	private static Waypoint folder() { return waypoint("f", Waypoint.Type.FOLDER); }
	private static Waypoint group() { return waypoint("g", Waypoint.Type.GROUP); }
	private static Waypoint clump() { return waypoint("c", Waypoint.Type.CLUMP); }

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
