package com.wwaypoints.client.screen;

import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;

import java.util.HashSet;
import java.util.Set;

final class WaypointListNavigationModel {
	private WaypointListNavigationModel() {
	}

	static boolean isRootScope(WaypointMenuNavigation.State nav) {
		return nav == null || nav.activeType() == WaypointMenuNavigation.ScopeType.ROOT;
	}

	static String activeFolderId(WaypointMenuNavigation.State nav) {
		if (nav == null || nav.activeType() != WaypointMenuNavigation.ScopeType.FOLDER) {
			return null;
		}
		return nav.activeId();
	}

	static boolean isContainerScope(WaypointMenuNavigation.State nav) {
		if (nav == null) {
			return false;
		}
		WaypointMenuNavigation.ScopeType type = nav.activeType();
		return type == WaypointMenuNavigation.ScopeType.FOLDER || type == WaypointMenuNavigation.ScopeType.GROUP;
	}

	static boolean isFolderScopeWithGroups(WaypointManager manager, WaypointMenuNavigation.State nav) {
		return activeFolderId(nav) != null && hasFolderToggleTargets(manager, nav);
	}

	static boolean hasFolderToggleTargets(WaypointManager manager, WaypointMenuNavigation.State nav) {
		if (isRootScope(nav)) {
			for (Waypoint waypoint : manager.getWaypoints()) {
				if (isTarget(manager, nav, waypoint)) return true;
			}
			return false;
		}
		String folderId = activeFolderId(nav);
		if (folderId == null) return false;
		FolderData folder = manager.getFolderData(folderId);
		if (folder == null) return false;
		for (String id : folder.getMemberIds()) {
			if (isTarget(manager, nav, manager.getById(id))) return true;
		}
		return false;
	}

	// The title button and its tooltip only need the first open target. Collect IDs only on a click.
	static boolean isFolderToggleOpen(WaypointManager manager, WaypointMenuNavigation.State nav,
		Set<String> foldedFolders, Set<String> foldedGroups) {
		if (!isRootScope(nav) && activeFolderId(nav) == null) return false;
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (!isTarget(manager, nav, waypoint)) continue;
			Set<String> folded = waypoint.getType() == Waypoint.Type.FOLDER ? foldedFolders : foldedGroups;
			if (!folded.contains(waypoint.getId())) return true;
		}
		return false;
	}

	record FoldTargets(Set<String> folders, Set<String> groups) {}

	static FoldTargets foldTargets(WaypointManager manager, WaypointMenuNavigation.State nav) {
		Set<String> folders = new HashSet<>();
		Set<String> groups = new HashSet<>();
		if (isRootScope(nav) || activeFolderId(nav) != null) {
			for (Waypoint waypoint : manager.getWaypoints()) {
				if (!isTarget(manager, nav, waypoint)) continue;
				(waypoint.getType() == Waypoint.Type.FOLDER ? folders : groups).add(waypoint.getId());
			}
		}
		return new FoldTargets(folders, groups);
	}

	private static boolean isTarget(WaypointManager manager, WaypointMenuNavigation.State nav, Waypoint waypoint) {
		return waypoint != null && (waypoint.getType() == Waypoint.Type.FOLDER || waypoint.getType() == Waypoint.Type.GROUP)
			&& (nav == null || nav.allowsWaypoint(manager, waypoint.getId()))
			&& !manager.isHiddenIncludingGroup(waypoint, nav);
	}
}







