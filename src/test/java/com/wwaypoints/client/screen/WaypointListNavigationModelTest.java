package com.wwaypoints.client.screen;

import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListNavigationModelTest {
	@Test
	void rootFolderToggleHasNoTargetsWithOnlyPlainWaypoints() {
		WaypointManager manager = manager(List.of(waypoint("home", Waypoint.Type.NORMAL)), Map.of(), Map.of());

		assertFalse(WaypointListNavigationModel.hasFolderToggleTargets(manager, new WaypointMenuNavigation.State()));
	}

	@Test
	void rootFolderToggleHasTargetsForFoldersOrGroups() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint group = waypoint("group", Waypoint.Type.GROUP);
		Waypoint item = waypoint("item", Waypoint.Type.NORMAL);
		GroupData groupData = new GroupData(group.getId());
		groupData.addMember(item.getId());
		WaypointManager folderManager = manager(List.of(folder), Map.of(), Map.of(folder.getId(), new FolderData(folder.getId())));
		WaypointManager groupManager = manager(List.of(group, item), Map.of(group.getId(), groupData), Map.of());

		assertTrue(WaypointListNavigationModel.hasFolderToggleTargets(folderManager, new WaypointMenuNavigation.State()));
		assertTrue(WaypointListNavigationModel.hasFolderToggleTargets(groupManager, new WaypointMenuNavigation.State()));
	}

	@Test
	void folderScopeToggleRequiresGroupsInThatFolder() {
		Waypoint emptyFolder = waypoint("empty-folder", Waypoint.Type.FOLDER);
		Waypoint groupFolder = waypoint("group-folder", Waypoint.Type.FOLDER);
		Waypoint group = waypoint("group", Waypoint.Type.GROUP);
		Waypoint item = waypoint("item", Waypoint.Type.NORMAL);
		GroupData groupData = new GroupData(group.getId());
		groupData.addMember(item.getId());
		FolderData emptyFolderData = new FolderData(emptyFolder.getId());
		FolderData groupFolderData = new FolderData(groupFolder.getId());
		groupFolderData.addMember(group.getId());
		WaypointManager manager = manager(
			List.of(emptyFolder, groupFolder, group, item),
			Map.of(group.getId(), groupData),
			Map.of(emptyFolder.getId(), emptyFolderData, groupFolder.getId(), groupFolderData)
		);
		WaypointMenuNavigation.State nav = new WaypointMenuNavigation.State();

		nav.enterFolder(emptyFolder.getId(), manager);
		assertFalse(WaypointListNavigationModel.hasFolderToggleTargets(manager, nav));

		nav.enterFolder(groupFolder.getId(), manager);
		assertTrue(WaypointListNavigationModel.hasFolderToggleTargets(manager, nav));
	}

	private static WaypointManager manager(List<Waypoint> waypoints, Map<String, GroupData> groups, Map<String, FolderData> folders) {
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(waypoints, Map.of(), groups, folders);
		return manager;
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
