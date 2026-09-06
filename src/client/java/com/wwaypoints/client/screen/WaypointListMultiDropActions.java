package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointMenuNavigation;
import java.util.List;

final class WaypointListMultiDropActions {
	private WaypointListMultiDropActions() {
	}

	static boolean handleDropMulti(WaypointListScreen screen, ListEntry dragged, ListEntry target, boolean dropAfter, double mouseX, double mouseY, boolean allowMoveInto) {
		if (dragged == null || target == null || dragged.waypoint == null || target.waypoint == null) {
			return false;
		}
		String permissionReason = WaypointListDropController.sharedFolderPermissionReason(screen, target);
		if (permissionReason != null) {
			screen.showStatusToast(permissionReason);
			return false;
		}
		if (screen.dragSelectionIds.size() <= 1) {
			return WaypointListSingleDropActions.handleDrop(screen, dragged, target, dropAfter, mouseX, allowMoveInto);
		}
		if (screen.dragSelectionInvalid) {
			return false;
		}
		if (screen.dragSelectionIds.contains(target.waypoint.getId())) {
			return false;
		}

		List<ListEntry> draggedEntries = screen.getMultiDragEntriesInListOrder();
		if (draggedEntries.size() <= 1) {
			return WaypointListSingleDropActions.handleDrop(screen, dragged, target, dropAfter, mouseX, allowMoveInto);
		}

		boolean headerTarget = target.folderHeader || target.groupHeader;
		boolean wantsMoveInto = headerTarget && allowMoveInto;

		if (screen.dragSelectionHasFolder) {
			return handleMultiFolderReorder(screen, draggedEntries, target, dropAfter, wantsMoveInto);
		}

		UndoState before = screen.captureUndoState();
		MultiDropTarget destination = resolveMultiDropTarget(screen, target, mouseX, allowMoveInto);
		if (!validateMultiDeathFolderDrop(screen, draggedEntries, destination)) {
			return false;
		}
		boolean changed = applyMultiDrop(screen, draggedEntries, target, destination, dropAfter);
		if (changed) {
			WaypointListSingleDropActions.finishSuccessfulDrop(screen, before);
		}
		return changed;
	}

	static boolean handleMultiFolderReorder(
		WaypointListScreen screen,
		List<ListEntry> entries,
		ListEntry target,
		boolean dropAfter,
		boolean wantsMoveInto
	) {
		if (target.waypoint.getType() != Waypoint.Type.FOLDER || wantsMoveInto) {
			return false;
		}
		String parentId = WaypointsClient.waypointManager.getFolderIdForWaypoint(target.waypoint.getId());
		for (ListEntry entry : entries) {
			if (entry == null || entry.waypoint == null
				|| !java.util.Objects.equals(parentId, WaypointsClient.waypointManager.getFolderIdForWaypoint(entry.waypoint.getId()))) return false;
		}
		UndoState before = screen.captureUndoState();
		boolean changed;
		if (parentId == null) changed = reorderTopLevelEntries(entries, target.waypoint.getId(), dropAfter);
		else {
			reorderFolderEntries(entries, parentId, target.waypoint.getId(), dropAfter);
			changed = true;
		}
		if (changed) {
			WaypointListSingleDropActions.finishSuccessfulDrop(screen, before);
		}
		return changed;
	}

	static MultiDropTarget resolveMultiDropTarget(WaypointListScreen screen, ListEntry target, double mouseX, boolean allowMoveInto) {
		String groupId = target.groupId;
		String folderId = target.folderId;
		if (!allowMoveInto) {
			WaypointMenuNavigation.State navigation = screen.nav();
			String activeGroupId = navigation != null && navigation.activeType() == WaypointMenuNavigation.ScopeType.GROUP
				? navigation.activeId() : null;
			String activeFolderId = navigation != null && navigation.activeType() == WaypointMenuNavigation.ScopeType.FOLDER
				? navigation.activeId() : null;
			groupId = WaypointListSingleDropActions.dropTargetContainerId(target.groupHeader, target.waypoint.getId(), groupId, activeGroupId);
			folderId = WaypointListSingleDropActions.dropTargetContainerId(target.folderHeader, target.waypoint.getId(), folderId, activeFolderId);
		}
		String topId = folderId != null ? folderId : (groupId != null ? groupId : target.waypoint.getId());
		boolean forceRoot = screen.isDragOutOfContainer(
			mouseX,
			screen.dragSelectionMinIndent,
			screen.dragSelectionGroupId != null || screen.dragSelectionFolderId != null
		);
		return forceRoot ? new MultiDropTarget(null, null, topId, true) : new MultiDropTarget(groupId, folderId, topId, false);
	}

	static boolean validateMultiDeathFolderDrop(WaypointListScreen screen, List<ListEntry> entries, MultiDropTarget target) {
		boolean anyDeath = false;
		boolean allDeath = true;
		for (ListEntry entry : entries) {
			if (entry == null || entry.waypoint == null) {
				continue;
			}
			boolean death = entry.waypoint.isDeathWaypoint();
			anyDeath |= death;
			allDeath &= death;
		}
		if (anyDeath) {
			boolean inDeaths = screen.dragSelectionFolderId != null && screen.isDeathsFolderId(screen.dragSelectionFolderId);
			boolean targetIsDeaths = target.folderId != null && screen.isDeathsFolderId(target.folderId);
			if (!allDeath || !inDeaths || !targetIsDeaths || target.groupId != null) {
				screen.showStatusToast("Death waypoints stay in the Deaths folder.");
				return false;
			}
		} else if (target.folderId != null && screen.isDeathsFolderId(target.folderId)) {
			screen.showStatusToast("The Deaths folder is separate.");
			return false;
		}
		return true;
	}

	static boolean applyMultiDrop(
		WaypointListScreen screen,
		List<ListEntry> entries,
		ListEntry targetEntry,
		MultiDropTarget destination,
		boolean dropAfter
	) {
		if (destination.groupId != null) {
			return dropMultipleIntoGroup(entries, targetEntry, destination.groupId, dropAfter);
		}
		if (destination.folderId != null) {
			return dropMultipleIntoFolder(entries, targetEntry, destination.folderId, dropAfter);
		}
		return dropMultipleAtRoot(entries, targetEntry, destination, dropAfter);
	}

	static boolean dropMultipleIntoGroup(List<ListEntry> entries, ListEntry target, String groupId, boolean dropAfter) {
		for (ListEntry entry : entries) {
			Waypoint waypoint = entry.waypoint;
			if (waypoint != null && (waypoint.getType() == Waypoint.Type.GROUP || waypoint.getType() == Waypoint.Type.FOLDER)) {
				return false;
			}
		}
		Waypoint group = WaypointsClient.waypointManager.getById(groupId);
		if (group == null || group.getType() != Waypoint.Type.GROUP) {
			return false;
		}
		boolean changed = false;
		for (ListEntry entry : entries) {
			if (entry.waypoint != null && entry.waypoint.getType() != Waypoint.Type.FOLDER) {
				changed |= WaypointsClient.waypointManager.addMemberToGroup(group, entry.waypoint);
			}
		}
		if (!target.groupHeader) {
			reorderGroupEntries(entries, groupId, target.waypoint.getId(), dropAfter);
		}
		return changed;
	}

	static boolean dropMultipleIntoFolder(List<ListEntry> entries, ListEntry target, String folderId, boolean dropAfter) {
		Waypoint folder = WaypointsClient.waypointManager.getById(folderId);
		if (folder == null || folder.getType() != Waypoint.Type.FOLDER) {
			return false;
		}
		boolean changed = false;
		for (ListEntry entry : entries) {
			Waypoint waypoint = entry.waypoint;
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			String groupId = WaypointsClient.waypointManager.getGroupIdForWaypoint(waypoint.getId());
			if (groupId != null) {
				WaypointsClient.waypointManager.removeWaypointFromGroup(waypoint.getId());
				changed = true;
			}
			String currentFolderId = WaypointsClient.waypointManager.getFolderIdForWaypoint(waypoint.getId());
			if (currentFolderId != null && !currentFolderId.equals(folderId)) {
				WaypointsClient.waypointManager.removeWaypointFromFolder(waypoint.getId());
				changed = true;
			}
			changed |= WaypointsClient.waypointManager.addMemberToFolder(folder, waypoint);
		}
		if (!target.folderHeader) {
			reorderFolderEntries(entries, folderId, target.waypoint.getId(), dropAfter);
		}
		return changed;
	}

	static boolean dropMultipleAtRoot(
		List<ListEntry> entries,
		ListEntry target,
		MultiDropTarget destination,
		boolean dropAfter
	) {
		boolean changed = false;
		for (ListEntry entry : entries) {
			Waypoint waypoint = entry.waypoint;
			if (waypoint == null || waypoint.getType() == Waypoint.Type.GROUP || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			if (WaypointsClient.waypointManager.getGroupIdForWaypoint(waypoint.getId()) != null) {
				WaypointsClient.waypointManager.removeWaypointFromGroup(waypoint.getId());
				changed = true;
			}
			if (WaypointsClient.waypointManager.getFolderIdForWaypoint(waypoint.getId()) != null) {
				WaypointsClient.waypointManager.removeWaypointFromFolder(waypoint.getId());
				changed = true;
			}
		}
		String anchorId = destination.forceRoot ? destination.topId : target.waypoint.getId();
		return reorderTopLevelEntries(entries, anchorId, dropAfter) || changed;
	}

	static boolean reorderTopLevelEntries(List<ListEntry> entries, String initialAnchorId, boolean dropAfter) {
		String anchorId = initialAnchorId;
		boolean changed = false;
		if (dropAfter) {
			for (ListEntry entry : entries) {
				String id = entry.waypoint.getId();
				changed |= WaypointsClient.waypointManager.moveWaypointAfter(id, anchorId);
				anchorId = id;
			}
		} else {
			for (int i = entries.size() - 1; i >= 0; i--) {
				String id = entries.get(i).waypoint.getId();
				changed |= WaypointsClient.waypointManager.moveWaypointBefore(id, anchorId);
				anchorId = id;
			}
		}
		return changed;
	}

	static void reorderGroupEntries(List<ListEntry> entries, String groupId, String initialAnchorId, boolean dropAfter) {
		String anchorId = initialAnchorId;
		if (dropAfter) {
			for (ListEntry entry : entries) {
				String id = entry.waypoint.getId();
				WaypointsClient.waypointManager.moveGroupMemberAfter(groupId, id, anchorId);
				anchorId = id;
			}
		} else {
			for (int i = entries.size() - 1; i >= 0; i--) {
				String id = entries.get(i).waypoint.getId();
				WaypointsClient.waypointManager.moveGroupMemberBefore(groupId, id, anchorId);
				anchorId = id;
			}
		}
	}

	static void reorderFolderEntries(List<ListEntry> entries, String folderId, String initialAnchorId, boolean dropAfter) {
		String anchorId = initialAnchorId;
		if (dropAfter) {
			for (ListEntry entry : entries) {
				String id = entry.waypoint.getId();
				WaypointsClient.waypointManager.moveFolderMemberAfter(folderId, id, anchorId);
				anchorId = id;
			}
		} else {
			for (int i = entries.size() - 1; i >= 0; i--) {
				String id = entries.get(i).waypoint.getId();
				WaypointsClient.waypointManager.moveFolderMemberBefore(folderId, id, anchorId);
				anchorId = id;
			}
		}
	}
}







