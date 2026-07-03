package com.wwaypoints.client.screen;

import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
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

	static boolean folderHasGroups(WaypointManager manager, String folderId) {
		if (folderId == null) {
			return false;
		}
		FolderData data = manager.getFolderData(folderId);
		if (data == null) {
			return false;
		}
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			Waypoint member = manager.getById(memberId);
			if (member == null || member.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			if (WaypointListRules.isHiddenInList(member)) {
				continue;
			}
			return true;
		}
		return false;
	}

	static boolean isFolderScopeWithGroups(WaypointManager manager, WaypointMenuNavigation.State nav) {
		String folderId = activeFolderId(nav);
		return folderId != null && folderHasGroups(manager, folderId);
	}

	static boolean hasFolderToggleTargets(WaypointManager manager, WaypointMenuNavigation.State nav) {
		if (isRootScope(nav)) {
			return hasVisibleRootFolderOrGroup(manager);
		}
		String folderId = activeFolderId(nav);
		return folderHasGroups(manager, folderId);
	}

	private static boolean hasVisibleRootFolderOrGroup(WaypointManager manager) {
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint == null || WaypointListRules.isHiddenInList(waypoint)) {
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.FOLDER || waypoint.getType() == Waypoint.Type.GROUP) {
				return true;
			}
		}
		return false;
	}

	static boolean anyFolderOpen(
		WaypointManager manager,
		Set<String> foldedFolderIds,
		Set<String> closingFolderIds
	) {
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) {
				continue;
			}
			if (WaypointListRules.isHiddenInList(waypoint)) {
				continue;
			}
			if (!foldedFolderIds.contains(waypoint.getId()) || closingFolderIds.contains(waypoint.getId())) {
				return true;
			}
		}
		return false;
	}

	static Set<String> collectVisibleFolderIds(WaypointManager manager) {
		Set<String> out = new HashSet<>();
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) {
				continue;
			}
			if (WaypointListRules.isHiddenInList(waypoint)) {
				continue;
			}
			out.add(waypoint.getId());
		}
		return out;
	}

	static Set<String> collectAllGroupIds(WaypointManager manager) {
		Set<String> out = new HashSet<>();
		Set<String> visiting = new HashSet<>();
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			collectGroupAndSubgroups(manager, waypoint.getId(), out, visiting);
		}
		return out;
	}

	static Set<String> collectGroupIdsInFolder(WaypointManager manager, String folderId) {
		Set<String> out = new HashSet<>();
		if (folderId == null) {
			return out;
		}
		FolderData data = manager.getFolderData(folderId);
		if (data == null) {
			return out;
		}
		Set<String> visiting = new HashSet<>();
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			Waypoint member = manager.getById(memberId);
			if (member == null || member.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			collectGroupAndSubgroups(manager, member.getId(), out, visiting);
		}
		return out;
	}

	static boolean anyGroupOpenInFolder(
		WaypointManager manager,
		String folderId,
		Set<String> foldedGroupIds,
		Set<String> closingGroupIds
	) {
		if (folderId == null) {
			return false;
		}
		FolderData data = manager.getFolderData(folderId);
		if (data == null) {
			return false;
		}
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			Waypoint member = manager.getById(memberId);
			if (member == null || member.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			if (WaypointListRules.isHiddenInList(member)) {
				continue;
			}
			if (!foldedGroupIds.contains(member.getId()) || closingGroupIds.contains(member.getId())) {
				return true;
			}
		}
		return false;
	}

	static boolean anyGroupOpen(
		WaypointManager manager,
		Set<String> foldedGroupIds,
		Set<String> closingGroupIds
	) {
		for (String id : collectAllGroupIds(manager)) {
			if (!foldedGroupIds.contains(id) || closingGroupIds.contains(id)) {
				return true;
			}
		}
		return false;
	}

	static boolean isFolderToggleOpen(
		WaypointManager manager,
		WaypointMenuNavigation.State nav,
		Set<String> foldedFolderIds,
		Set<String> closingFolderIds,
		Set<String> foldedGroupIds,
		Set<String> closingGroupIds
	) {
		if (isRootScope(nav)) {
			return anyFolderOpen(manager, foldedFolderIds, closingFolderIds)
				|| anyGroupOpen(manager, foldedGroupIds, closingGroupIds);
		}
		String folderId = activeFolderId(nav);
		return anyGroupOpenInFolder(manager, folderId, foldedGroupIds, closingGroupIds);
	}

	private static void collectGroupAndSubgroups(
		WaypointManager manager,
		String groupId,
		Set<String> out,
		Set<String> visiting
	) {
		if (groupId == null || out == null || visiting == null) {
			return;
		}
		if (!visiting.add(groupId)) {
			return;
		}
		Waypoint group = manager.getById(groupId);
		if (group == null || group.getType() != Waypoint.Type.GROUP) {
			return;
		}
		if (WaypointListRules.isHiddenInList(group)) {
			return;
		}
		out.add(groupId);
		GroupData data = manager.getGroupData(groupId);
		if (data == null) {
			return;
		}
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			Waypoint member = manager.getById(memberId);
			if (member == null || member.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			collectGroupAndSubgroups(manager, member.getId(), out, visiting);
		}
	}
}







