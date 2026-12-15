package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointFolderHierarchyTest {
	@Test
	void nestedFolderMoveMaintainsOneParentAndRejectsCycleWithoutDetaching() {
		WaypointManager manager = managerWithFolders("a", "b", "c");
		Waypoint a = manager.getById("a");
		Waypoint b = manager.getById("b");
		Waypoint c = manager.getById("c");

		assertTrue(manager.addMemberToFolder(a, b));
		assertTrue(manager.addMemberToFolder(c, b));
		assertEquals(List.of("c"), manager.getFolderPathForWaypoint("b"));
		assertFalse(manager.addMemberToFolder(b, c));
		assertNull(manager.getFolderIdForWaypoint("c"));
		assertEquals("c", manager.getFolderIdForWaypoint("b"));
		assertFalse(manager.getFolderData("a").getMemberIds().contains("b"));
	}

	@Test
	void depthLimitAccountsForMovedSubtree() {
		WaypointManager manager = managerWithFolders(ids(3));
		assertTrue(manager.addMemberToFolder(manager.getById("f1"), manager.getById("f2")));
		assertFalse(manager.addMemberToFolder(manager.getById("f0"), manager.getById("f1")));
		assertNull(manager.getFolderIdForWaypoint("f1"));
		assertEquals("f1", manager.getFolderIdForWaypoint("f2"));
	}

	@Test
	void replaceAllKeepsValidNestingAndRepairsCycles() {
		Waypoint a = waypoint("a", Waypoint.Type.FOLDER);
		Waypoint b = waypoint("b", Waypoint.Type.FOLDER);
		Waypoint item = waypoint("item", Waypoint.Type.NORMAL);
		FolderData ad = new FolderData("a");
		ad.addMember("b");
		FolderData bd = new FolderData("b");
		bd.addMember("a");
		bd.addMember("item");
		WaypointManager manager = new WaypointManager();

		manager.replaceAll(List.of(a, b, item), Map.of(), Map.of(), orderedFolders(ad, bd));

		assertEquals("a", manager.getFolderIdForWaypoint("b"));
		assertNull(manager.getFolderIdForWaypoint("a"));
		assertEquals("b", manager.getFolderIdForWaypoint("item"));
		assertFalse(manager.getFolderData("b").getMemberIds().contains("a"));
	}

	@Test
	void replaceAllFlattensFoldersBeyondTheSecondLevel() {
		Waypoint a = waypoint("a", Waypoint.Type.FOLDER);
		Waypoint b = waypoint("b", Waypoint.Type.FOLDER);
		Waypoint c = waypoint("c", Waypoint.Type.FOLDER);
		FolderData ad = new FolderData("a");
		ad.addMember("b");
		FolderData bd = new FolderData("b");
		bd.addMember("c");
		WaypointManager manager = new WaypointManager();

		manager.replaceAll(List.of(a, b, c), Map.of(), Map.of(), orderedFolders(ad, bd, new FolderData("c")));

		assertEquals("a", manager.getFolderIdForWaypoint("b"));
		assertNull(manager.getFolderIdForWaypoint("c"));
	}

	@Test
	void groupedMembersKeepScopeVisibilityAndNearestLockAfterMovingTheGroup() {
		var outer = waypoint("outer", Waypoint.Type.FOLDER);
		var inner = waypoint("inner", Waypoint.Type.FOLDER);
		var group = waypoint("g", Waypoint.Type.GROUP);
		var item = waypoint("item", Waypoint.Type.NORMAL);
		var outerData = new FolderData("outer");
		outerData.addMember("inner");
		var innerData = new FolderData("inner");
		innerData.addMember("g");
		var groupData = new GroupData("g");
		groupData.addMember("item");
		var manager = new WaypointManager();
		manager.replaceAll(List.of(outer, inner, group, item), Map.of(), Map.of("g", groupData),
			orderedFolders(outerData, innerData));

		outer.setHidden(true);
		outer.setLocked(true);
		inner.setLocked(true);
		group.setHidden(true);
		var nav = new WaypointMenuNavigation.State();
		nav.enterFolder("inner", manager);
		assertFalse(nav.allowsWaypoint(manager, "inner"));
		assertTrue(nav.allowsWaypoint(manager, "item"));
		assertTrue(manager.isHiddenIncludingGroup(item, nav));
		assertSame(inner, manager.lockedContainerFor(item));
		nav.enterGroup("g", manager);
		assertFalse(manager.isHiddenIncludingGroup(item, nav));
		group.setLocked(true);
		assertSame(group, manager.lockedContainerFor(item));

		nav.goBack();
		manager.removeWaypointFromFolder("g");
		assertFalse(nav.allowsWaypoint(manager, "item"));
		group.setLocked(false);
		assertFalse(manager.isLockedIncludingContainers(item));
		assertTrue(manager.getFolderPathForWaypoint("item").isEmpty());
	}

	@Test
	void outerFolderVisibilityAndLockReachDeepDescendant() {
		Waypoint outer = waypoint("outer", Waypoint.Type.FOLDER);
		Waypoint inner = waypoint("inner", Waypoint.Type.FOLDER);
		Waypoint item = waypoint("item", Waypoint.Type.NORMAL);
		FolderData outerData = new FolderData("outer");
		outerData.addMember("inner");
		FolderData innerData = new FolderData("inner");
		innerData.addMember("item");
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(outer, inner, item), Map.of(), Map.of(), orderedFolders(outerData, innerData));

		outer.setHidden(true);
		outer.setLocked(true);
		assertTrue(manager.isHiddenIncludingGroup(item));
		assertTrue(manager.isLockedIncludingContainers(item));
		assertSame(outer, manager.lockedContainerFor(item));

		WaypointMenuNavigation.State navigation = new WaypointMenuNavigation.State();
		navigation.enterFolder("inner", manager);
		assertEquals(List.of("outer", "inner"), navigation.stack().stream().map(WaypointMenuNavigation.Entry::id).toList());
		assertFalse(manager.isHiddenIncludingGroup(item, navigation));
		assertTrue(navigation.allowsWaypoint(manager, "item"));
	}

	@Test
	void versionTenStorageRoundTripPreservesNestedFolders() {
		WaypointManager source = managerWithFolders("outer", "inner");
		Waypoint item = source.createWaypointWithId("item", BlockPos.ZERO, "item", 0xFFFFFF,
			"minecraft:stone", false, Waypoint.Type.NORMAL);
		assertTrue(source.addMemberToFolder(source.getById("outer"), source.getById("inner")));
		assertTrue(source.addMemberToFolder(source.getById("inner"), item));

		var json = WaypointStorageSerializer.buildRoot(source.getWaypoints(), source.getClumpsByIdInternal(),
			source.getGroupsByIdInternal(), source.getFoldersByIdInternal(), Set.of(), Set.of(), List.of());
		assertEquals(10, json.get("format").getAsInt());
		WaypointStorage.LoadResult loaded = WaypointStorageV10Reader.loadV10(json);
		WaypointManager restored = new WaypointManager();
		restored.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());

		assertEquals("outer", restored.getFolderIdForWaypoint("inner"));
		assertEquals(List.of("outer", "inner"), restored.getFolderPathForWaypoint("item"));
	}

	private static WaypointManager managerWithFolders(String... ids) {
		List<Waypoint> folders = new ArrayList<>();
		Map<String, FolderData> data = new LinkedHashMap<>();
		for (String id : ids) {
			folders.add(waypoint(id, Waypoint.Type.FOLDER));
			data.put(id, new FolderData(id));
		}
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(folders, Map.of(), Map.of(), data);
		return manager;
	}

	private static String[] ids(int count) {
		String[] ids = new String[count];
		for (int i = 0; i < count; i++) ids[i] = "f" + i;
		return ids;
	}

	private static Map<String, FolderData> orderedFolders(FolderData... folders) {
		Map<String, FolderData> result = new LinkedHashMap<>();
		for (FolderData folder : folders) result.put(folder.getId(), folder);
		return result;
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
