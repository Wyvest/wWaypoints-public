package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListLiveHashTest {
	@Test
	void dragCanOutliveItsRowEvenWithoutASelection() {
		var manager = new WaypointManager();
		var original = new Waypoint("point", BlockPos.ZERO, "Test", 0, "", false, Waypoint.Type.NORMAL);
		var drag = new ListEntry(original, null, null, 0, false, false);
		manager.replaceAll(List.of(original), Map.of());
		assertFalse(WaypointListTickController.hasStaleRows(manager, null, drag));
		var replacement = new Waypoint("point", BlockPos.ZERO, "Test", 0, "", false, Waypoint.Type.NORMAL);
		manager.replaceAll(List.of(replacement), Map.of());
		assertTrue(WaypointListTickController.hasStaleRows(manager, null, drag));
		assertTrue(WaypointListTickController.hasStaleRows(manager, replacement, drag));
		assertTrue(WaypointListTickController.hasStaleRows(manager, original, null));
		assertFalse(WaypointListTickController.hasStaleRows(manager, replacement, null));
	}

	@Test
	void tracksClumpOpenStatePositionChangesAndReplacementOfEqualSize() {
		var manager = new WaypointManager();
		var clump = new Waypoint("c", BlockPos.ZERO, "Clump", 0, "", false, Waypoint.Type.CLUMP);
		var data = new ClumpData("c");
		data.putMember(new ClumpData.Member(BlockPos.ZERO, "", 0, ""));
		manager.replaceAll(List.of(clump), Map.of("c", data));
		long initial = WaypointListLiveHash.compute(manager);
		data.setOpen(true);
		long opened = WaypointListLiveHash.compute(manager);
		assertNotEquals(initial, opened);
		data.removeMember(BlockPos.ZERO);
		data.putMember(new ClumpData.Member(new BlockPos(3, 1, -4), "", 0, ""));
		assertNotEquals(opened, WaypointListLiveHash.compute(manager));
		var replacement = new ClumpData("c");
		replacement.setOpen(true);
		replacement.putMember(new ClumpData.Member(new BlockPos(1, 2, 3), "", 0, ""));
		manager.replaceAll(List.of(clump), Map.of("c", replacement));
		assertNotEquals(opened, WaypointListLiveHash.compute(manager));
	}

	@Test
	void noticesEqualLookingReplacementAndDynamicHeightSearchChanges() {
		WaypointManager manager = new WaypointManager();
		Waypoint original = new Waypoint("point", BlockPos.ZERO, "Test", 0, "", false, Waypoint.Type.NORMAL);
		Waypoint replacement = new Waypoint("point", BlockPos.ZERO, "Test", 0, "", false, Waypoint.Type.NORMAL);
		manager.replaceAll(List.of(original), Map.of());
		long before = WaypointListLiveHash.compute(manager);
		manager.replaceAll(List.of(replacement), Map.of());
		long reloaded = WaypointListLiveHash.compute(manager);
		assertNotEquals(before, reloaded);
		replacement.setDynamicY(true);
		long dynamic = WaypointListLiveHash.compute(manager);
		assertNotEquals(reloaded, dynamic);
		replacement.setDynamicYOffset(-1.25);
		assertNotEquals(dynamic, WaypointListLiveHash.compute(manager));
	}

	@Test
	void noticesDistinctNamesWithTheSameJavaStringHash() {
		WaypointManager manager = new WaypointManager();
		Waypoint waypoint = waypoint(manager, "Aa");
		long before = WaypointListLiveHash.compute(manager);
		waypoint.setName("BB");
		assertNotEquals(before, WaypointListLiveHash.compute(manager));
	}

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
