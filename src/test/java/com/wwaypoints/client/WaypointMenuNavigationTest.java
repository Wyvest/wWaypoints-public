package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointMenuNavigationTest {
	@Test
	void backAndForwardPreserveFolderGroupPath() {
		WaypointManager manager = managerWithFolderGroupItem();
		WaypointMenuNavigation.State state = new WaypointMenuNavigation.State();

		state.enterGroup("group", manager);
		assertEquals(List.of(
			new WaypointMenuNavigation.Entry(WaypointMenuNavigation.ScopeType.FOLDER, "folder"),
			new WaypointMenuNavigation.Entry(WaypointMenuNavigation.ScopeType.GROUP, "group")
		), state.stack());
		assertFalse(state.canGoForward());

		state.goBack();
		assertEquals(WaypointMenuNavigation.ScopeType.FOLDER, state.activeType());
		assertEquals("folder", state.activeId());
		assertTrue(state.canGoForward());

		state.goBack();
		assertEquals(WaypointMenuNavigation.ScopeType.ROOT, state.activeType());
		assertTrue(state.canGoForward());
		assertFalse(state.sanitize(manager));
		assertTrue(state.canGoForward());

		state.goForward(manager);
		assertEquals(WaypointMenuNavigation.ScopeType.FOLDER, state.activeType());
		assertEquals("folder", state.activeId());
		assertTrue(state.canGoForward());

		state.goForward(manager);
		assertEquals(WaypointMenuNavigation.ScopeType.GROUP, state.activeType());
		assertEquals("group", state.activeId());
		assertFalse(state.canGoForward());
	}

	@Test
	void enteringNewTargetClearsForwardHistory() {
		WaypointManager manager = managerWithFolderGroupItem();
		WaypointMenuNavigation.State state = new WaypointMenuNavigation.State();

		state.enterGroup("group", manager);
		state.goBack();
		assertTrue(state.canGoForward());

		state.enterItem("item", manager);
		assertEquals(WaypointMenuNavigation.ScopeType.ITEM, state.activeType());
		assertFalse(state.canGoForward());
	}

	private static WaypointManager managerWithFolderGroupItem() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint group = waypoint("group", Waypoint.Type.GROUP);
		Waypoint item = waypoint("item", Waypoint.Type.NORMAL);

		FolderData folderData = new FolderData(folder.getId());
		folderData.addMember(group.getId());
		GroupData groupData = new GroupData(group.getId());
		groupData.addMember(item.getId());

		WaypointManager manager = new WaypointManager();
		manager.replaceAll(
			List.of(folder, group, item),
			Map.of(),
			Map.of(group.getId(), groupData),
			Map.of(folder.getId(), folderData)
		);
		return manager;
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "", false, type);
	}
}
