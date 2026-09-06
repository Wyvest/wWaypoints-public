package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.WaypointMenuNavigation;

final class WaypointListFoldActions {
	private WaypointListFoldActions() {
	}

	static void toggleAllFoldersFolded(WaypointListScreen screen) {
		if (screen.isSearchActive()) {
			return;
		}
		boolean root = screen.isRootScope();
		boolean folderScopeWithGroups = screen.isFolderScopeWithGroups();
		if (!root && !folderScopeWithGroups) {
			return;
		}
		if (!root) {
			WaypointMenuNavigation.State nav = screen.nav();
			toggleAllContainersFoldedInFolder(screen, nav != null ? nav.activeId() : null);
			return;
		}
		java.util.Set<String> folderIds = WaypointListNavigationModel.collectVisibleFolderIds(WaypointsClient.waypointManager);
		java.util.Set<String> groupIds = WaypointListNavigationModel.collectAllGroupIds(WaypointsClient.waypointManager);
		if (folderIds.isEmpty() && groupIds.isEmpty()) {
			return;
		}
		boolean closingAll = WaypointListNavigationModel.anyFolderOpen(WaypointsClient.waypointManager, screen.foldedFolderIds, screen.closingFolderIds)
			|| WaypointListNavigationModel.anyGroupOpen(WaypointsClient.waypointManager, screen.foldedGroupIds, screen.closingGroupIds);
		java.util.Set<String> animatedFolderIds = new java.util.HashSet<>();
		java.util.Set<String> animatedGroupIds = new java.util.HashSet<>();
		if (closingAll) {
			animatedFolderIds = WaypointListFoldAnimationModel.startClosing(folderIds, screen.foldedFolderIds, screen.closingFolderIds, screen::setFolderAnimTarget);
			animatedGroupIds = WaypointListFoldAnimationModel.startClosing(groupIds, screen.foldedGroupIds, screen.closingGroupIds, screen::setGroupAnimTarget);
		} else {
			animatedFolderIds = WaypointListFoldAnimationModel.startOpening(folderIds, screen.foldedFolderIds, screen.closingFolderIds, screen::setFolderAnimTarget);
			screen.persistFoldedFoldersForCurrentContext();
			animatedGroupIds = WaypointListFoldAnimationModel.startOpening(groupIds, screen.foldedGroupIds, screen.closingGroupIds, screen::setGroupAnimTarget);
			screen.persistFoldedGroupsForCurrentContext();
			screen.applySearchFilter();
			screen.rebuildList();
			screen.updateActionButtons();
		}
		screen.setFolderToggleAnimationTracking(animatedFolderIds, animatedGroupIds, !closingAll);
		WaypointsClient.saveWaypoints();
	}

	static void toggleAllContainersFoldedInFolder(WaypointListScreen screen, String folderId) {
		if (folderId == null) {
			return;
		}
		FolderData data = WaypointsClient.waypointManager.getFolderData(folderId);
		if (data == null) {
			return;
		}
		java.util.Set<String> groupIds = WaypointListNavigationModel.collectGroupIdsInFolder(WaypointsClient.waypointManager, folderId);
		java.util.Set<String> folderIds = WaypointListNavigationModel.collectFolderIdsInFolder(WaypointsClient.waypointManager, folderId);
		if (groupIds.isEmpty() && folderIds.isEmpty()) return;
		boolean closingAll = WaypointListNavigationModel.anyFolderOpenInFolder(WaypointsClient.waypointManager, folderId, screen.foldedFolderIds, screen.closingFolderIds)
			|| WaypointListNavigationModel.anyGroupOpenInFolder(WaypointsClient.waypointManager, folderId, screen.foldedGroupIds, screen.closingGroupIds);
		if (closingAll) {
			WaypointListFoldAnimationModel.startClosing(folderIds, screen.foldedFolderIds, screen.closingFolderIds, screen::setFolderAnimTarget);
			WaypointListFoldAnimationModel.startClosing(groupIds, screen.foldedGroupIds, screen.closingGroupIds, screen::setGroupAnimTarget);
		} else {
			WaypointListFoldAnimationModel.startOpening(folderIds, screen.foldedFolderIds, screen.closingFolderIds, screen::setFolderAnimTarget);
			screen.persistFoldedFoldersForCurrentContext();
			WaypointListFoldAnimationModel.startOpening(groupIds, screen.foldedGroupIds, screen.closingGroupIds, screen::setGroupAnimTarget);
			screen.persistFoldedGroupsForCurrentContext();
			screen.applySearchFilter();
			screen.rebuildList();
			screen.updateActionButtons();
		}
		WaypointsClient.saveWaypoints();
	}
}







