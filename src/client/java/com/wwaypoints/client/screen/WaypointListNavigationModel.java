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
		return folderHasGroups(manager, folderId, new HashSet<>());
	}

	static boolean folderHasContainers(WaypointManager manager, String folderId) {
		FolderData data = manager.getFolderData(folderId);
		if (data == null) return false;
		for (String memberId : data.getMemberIds()) {
			Waypoint member = manager.getById(memberId);
			if (member != null && !WaypointListRules.isHiddenInList(member)
				&& (member.getType() == Waypoint.Type.FOLDER || member.getType() == Waypoint.Type.GROUP)) return true;
		}
		return false;
	}

	private static boolean folderHasGroups(WaypointManager manager, String folderId, Set<String> visiting) {
		if (folderId == null) {
			return false;
		}
		if (!visiting.add(folderId)) return false;
		FolderData data = manager.getFolderData(folderId);
		if (data == null) {
			return false;
		}
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			Waypoint member = manager.getById(memberId);
			if (member != null && member.getType() == Waypoint.Type.FOLDER
				&& folderHasGroups(manager, member.getId(), visiting)) return true;
			if (member == null || member.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			if (WaypointListRules.isHiddenInList(member)) {
				continue;
			}
			return true;
		}
		visiting.remove(folderId);
		return false;
	}

	static boolean isFolderScopeWithGroups(WaypointManager manager, WaypointMenuNavigation.State nav) {
		String folderId = activeFolderId(nav);
		return folderId != null && folderHasContainers(manager, folderId);
	}

	static boolean hasFolderToggleTargets(WaypointManager manager, WaypointMenuNavigation.State nav) {
		if (isRootScope(nav)) {
			return hasVisibleRootFolderOrGroup(manager);
		}
		String folderId = activeFolderId(nav);
		return folderHasContainers(manager, folderId);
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
		collectContainerIdsInFolder(manager, folderId, null, out, new HashSet<>());
		return out;
	}

	static Set<String> collectFolderIdsInFolder(WaypointManager manager, String folderId) {
		Set<String> out = new HashSet<>();
		collectContainerIdsInFolder(manager, folderId, out, null, new HashSet<>());
		return out;
	}

	private static void collectContainerIdsInFolder(WaypointManager manager, String folderId,
		Set<String> folderIds, Set<String> groupIds, Set<String> visiting) {
		if (folderId == null || !visiting.add(folderId)) return;
		FolderData data = manager.getFolderData(folderId);
		if (data == null) return;
		for (String memberId : data.getMemberIds()) {
			Waypoint member = manager.getById(memberId);
			if (member == null || WaypointListRules.isHiddenInList(member)) continue;
			if (member.getType() == Waypoint.Type.FOLDER) {
				if (folderIds != null) folderIds.add(memberId);
				collectContainerIdsInFolder(manager, memberId, folderIds, groupIds, visiting);
			} else if (member.getType() == Waypoint.Type.GROUP && groupIds != null) {
				collectGroupAndSubgroups(manager, memberId, groupIds, new HashSet<>());
			}
		}
	}

	static boolean anyGroupOpenInFolder(
		WaypointManager manager,
		String folderId,
		Set<String> foldedGroupIds,
		Set<String> closingGroupIds
	) {
		for (String groupId : collectGroupIdsInFolder(manager, folderId)) {
			if (!foldedGroupIds.contains(groupId) || closingGroupIds.contains(groupId)) return true;
		}
		return false;
	}

	static boolean anyFolderOpenInFolder(WaypointManager manager, String folderId,
		Set<String> foldedFolderIds, Set<String> closingFolderIds) {
		for (String childId : collectFolderIdsInFolder(manager, folderId)) {
			if (!foldedFolderIds.contains(childId) || closingFolderIds.contains(childId)) return true;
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
		return anyFolderOpenInFolder(manager, folderId, foldedFolderIds, closingFolderIds)
			|| anyGroupOpenInFolder(manager, folderId, foldedGroupIds, closingGroupIds);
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







