package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotEquals;

class WaypointListLiveHashTest {
	@Test
	void changesWhenOnlyLockStateChanges() {
		WaypointManager manager = new WaypointManager();
		Waypoint waypoint = waypoint(manager, "Waypoint");
		long before = WaypointListLiveHash.compute(manager);

		waypoint.setLocked(true);

		assertNotEquals(before, WaypointListLiveHash.compute(manager));
	}

	@Test
	void changesWhenOnlyGroupMemberOrderChanges() {
		WaypointManager manager = new WaypointManager();
		Waypoint group = manager.createEmptyGroup("Group", BlockPos.ZERO, 0xFFFFFF);
		Waypoint first = waypoint(manager, "First");
		Waypoint second = waypoint(manager, "Second");
		manager.addMemberToGroup(group, first);
		manager.addMemberToGroup(group, second);
		long before = WaypointListLiveHash.compute(manager);

		manager.getGroupData(group.getId()).setMemberOrder(List.of(second.getId(), first.getId()));

		assertNotEquals(before, WaypointListLiveHash.compute(manager));
	}

	@Test
	void changesWhenOnlyFolderMemberOrderChanges() {
		WaypointManager manager = new WaypointManager();
		Waypoint folder = manager.createEmptyFolder("Folder", 0xFFFFFF);
		Waypoint first = waypoint(manager, "First");
		Waypoint second = waypoint(manager, "Second");
		manager.addMemberToFolder(folder, first);
		manager.addMemberToFolder(folder, second);
		long before = WaypointListLiveHash.compute(manager);

		manager.getFolderData(folder.getId()).setMemberOrder(List.of(second.getId(), first.getId()));

		assertNotEquals(before, WaypointListLiveHash.compute(manager));
	}

	private static Waypoint waypoint(WaypointManager manager, String name) {
		return manager.createWaypoint(BlockPos.ZERO, name, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
