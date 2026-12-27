package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import java.util.HashSet;
import java.util.Set;

final class WaypointListFoldActions {
	private WaypointListFoldActions() {
	}

	static void toggleRow(WaypointListScreen screen, ListEntry entry) {
		String id = entry.waypoint.getId();
		if (entry.folderHeader) {
			apply(screen, Set.of(id), Set.of(), screen.foldedFolderIds.contains(id), false);
		} else {
			apply(screen, Set.of(), Set.of(id), screen.foldedGroupIds.contains(id), false);
		}
	}

	static void toggleAllFoldersFolded(WaypointListScreen screen) {
		if (screen.isSearchActive()) return;
		boolean root = screen.isRootScope();
		var targets = WaypointListNavigationModel.foldTargets(WaypointsClient.waypointManager, screen.nav());
		Set<String> folders = targets.folders();
		Set<String> groups = targets.groups();
		if (folders.isEmpty() && groups.isEmpty()) return;
		boolean open = screen.foldedFolderIds.containsAll(folders) && screen.foldedGroupIds.containsAll(groups);
		apply(screen, folders, groups, open, root);
	}

	private static void apply(WaypointListScreen screen, Set<String> folders, Set<String> groups, boolean open, boolean trackToggle) {
		if (!open) UiInlineNumberInput.finishFocused(screen);
		Set<String> changedFolders = WaypointListFoldAnimationModel.setOpen(
			folders, open, screen.foldedFolderIds, screen.closingFolderIds, screen::setFolderAnimTarget);
		Set<String> changedGroups = WaypointListFoldAnimationModel.setOpen(
			groups, open, screen.foldedGroupIds, screen.closingGroupIds, screen::setGroupAnimTarget);
		if (!changedFolders.isEmpty()) screen.persistFoldedFoldersForCurrentContext();
		if (!changedGroups.isEmpty()) screen.persistFoldedGroupsForCurrentContext();
		if (trackToggle) screen.setFolderToggleAnimationTracking(changedFolders, changedGroups, open);
		boolean animate = UiAnimations.enabled();
		if (!animate) screen.resetFoldAnimations();
		if (open || !animate) {
			screen.applySearchFilter();
			screen.rebuildList();
			screen.updateActionButtons();
		}
		if (!open) {
			Set<String> closed = new HashSet<>(folders);
			closed.addAll(groups);
			WaypointListSelectionController.reconcileAfterFold(screen,
				WaypointListSelectionController.rowsOutsideClosed(screen.listEntries, closed));
		}
		WaypointsClient.saveWaypoints();
	}
}







