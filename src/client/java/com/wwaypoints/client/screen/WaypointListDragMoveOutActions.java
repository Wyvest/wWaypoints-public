package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointMenuNavigation;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class WaypointListDragMoveOutActions {
	private WaypointListDragMoveOutActions() {
	}

	static WaypointMenuNavigation.Entry parentNavigationEntry(WaypointListScreen screen) {
		WaypointMenuNavigation.State n = screen.nav();
		if (n == null) {
			return null;
		}
		List<WaypointMenuNavigation.Entry> stack = n.stack();
		if (stack.isEmpty()) {
			return null;
		}
		int parentIdx = stack.size() - 2;
		if (parentIdx < 0) {
			return null;
		}
		return stack.get(parentIdx);
	}

	static boolean moveDragSelectionToRootFromContainer(WaypointListScreen screen) {
		if (screen.dragSelectionInvalid) {
			return false;
		}
		if (screen.dragSelectionGroupId == null && screen.dragSelectionFolderId == null) {
			return false;
		}
		List<ListEntry> draggedEntries = screen.dragSelectionIds.size() > 1
			? screen.getMultiDragEntriesInListOrder()
			: (screen.draggingEntry != null ? List.of(screen.draggingEntry) : List.of());
		if (draggedEntries.isEmpty()) {
			return false;
		}
		List<Waypoint> draggedWaypoints = draggedEntries.stream().filter(entry -> entry != null && entry.waypoint != null)
			.map(entry -> entry.waypoint).toList();
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canMutate(
			WaypointsClient.waypointManager, draggedWaypoints, true);
		if (!permission.allowed()) {
			screen.showStatusToast(permission.reason());
			return false;
		}
		Set<String> movingIds = new HashSet<>();
		for (ListEntry entry : draggedEntries) {
			if (entry == null || entry.waypoint == null) continue;
			String id = entry.waypoint.getId();
			if (id != null) {
				movingIds.add(id);
			}
		}

		boolean anyDeath = false;
		boolean allDeath = true;
		for (ListEntry entry : draggedEntries) {
			if (entry == null || entry.waypoint == null) continue;
			boolean isDeath = entry.waypoint.isDeathWaypoint();
			anyDeath |= isDeath;
			allDeath &= isDeath;
		}
		if (anyDeath) {
			screen.showStatusToast("Death waypoints stay in the Deaths folder.");
			return false;
		}

		UndoState before = screen.captureUndoState();
		boolean changed = false;
		for (ListEntry entry : draggedEntries) {
			Waypoint waypoint = entry.waypoint;
			if (waypoint == null) {
				continue;
			}
			String id = waypoint.getId();
			String groupId = WaypointsClient.waypointManager.getGroupIdForWaypoint(id);
			if (groupId != null) {
				WaypointsClient.waypointManager.removeWaypointFromGroup(id);
				changed = true;
			}
			String folderId = WaypointsClient.waypointManager.getFolderIdForWaypoint(id);
			if (folderId != null) {
				WaypointsClient.waypointManager.removeWaypointFromFolder(id);
				changed = true;
			}
		}

		String anchorId = WaypointListDragRules.lastRootAnchorId(WaypointsClient.waypointManager, movingIds);
		if (anchorId != null) {
			for (ListEntry entry : draggedEntries) {
				if (entry == null || entry.waypoint == null) continue;
				String id = entry.waypoint.getId();
				changed |= WaypointsClient.waypointManager.moveWaypointAfter(id, anchorId);
				anchorId = id;
			}
		}

		if (changed) {
			WaypointListSingleDropActions.finishSuccessfulDrop(screen, before);
		}
		return changed;
	}

	static boolean moveDragSelectionToParent(WaypointListScreen screen) {
		if (!screen.isContainerScope()) {
			return false;
		}
		if (screen.dragSelectionInvalid) {
			return false;
		}
		List<ListEntry> draggedEntries = screen.dragSelectionIds.size() > 1
			? screen.getMultiDragEntriesInListOrder()
			: (screen.draggingEntry != null ? List.of(screen.draggingEntry) : List.of());
		if (draggedEntries.isEmpty()) {
			return false;
		}
		List<Waypoint> draggedWaypoints = draggedEntries.stream().filter(entry -> entry != null && entry.waypoint != null)
			.map(entry -> entry.waypoint).toList();
		Set<String> movingIds = new HashSet<>();
		for (ListEntry entry : draggedEntries) {
			if (entry == null || entry.waypoint == null) continue;
			String id = entry.waypoint.getId();
			if (id != null) {
				movingIds.add(id);
			}
		}

		boolean anyDeath = false;
		boolean allDeath = true;
		for (ListEntry entry : draggedEntries) {
			if (entry == null || entry.waypoint == null) continue;
			boolean isDeath = entry.waypoint.isDeathWaypoint();
			anyDeath |= isDeath;
			allDeath &= isDeath;
		}

		WaypointMenuNavigation.Entry parent = parentNavigationEntry(screen);
		String parentFolderId = parent != null && parent.type() == WaypointMenuNavigation.ScopeType.FOLDER ? parent.id() : null;
		Waypoint parentFolder = parentFolderId != null ? WaypointsClient.waypointManager.getById(parentFolderId) : null;
		WaypointListMutationPolicy.Decision permission = parentFolder != null
			? WaypointListMutationPolicy.canMoveInto(WaypointsClient.waypointManager, draggedWaypoints, parentFolder)
			: WaypointListMutationPolicy.canMutate(WaypointsClient.waypointManager, draggedWaypoints, true);
		if (!permission.allowed()) {
			screen.showStatusToast(permission.reason());
			return false;
		}
		UndoState before = screen.captureUndoState();
		boolean parentIsDeaths = parentFolderId != null && screen.isDeathsFolderId(parentFolderId);
		boolean inDeaths = false;
		WaypointMenuNavigation.State n = screen.nav();
		if (n != null && n.activeType() == WaypointMenuNavigation.ScopeType.FOLDER) {
			String activeFolderId = n.activeId();
			inDeaths = activeFolderId != null && screen.isDeathsFolderId(activeFolderId);
		} else if (n != null && n.activeType() == WaypointMenuNavigation.ScopeType.GROUP) {
			String groupId = n.activeId();
			String groupFolderId = groupId != null ? WaypointsClient.waypointManager.getFolderIdForWaypoint(groupId) : null;
			inDeaths = groupFolderId != null && screen.isDeathsFolderId(groupFolderId);
		}

		if (anyDeath) {
			if (!allDeath || !inDeaths || !parentIsDeaths) {
				screen.showStatusToast("Death waypoints stay in the Deaths folder.");
				return false;
			}
		} else if (parentIsDeaths) {
			screen.showStatusToast("The Deaths folder is separate.");
			return false;
		}

		boolean changed = false;
		if (parentFolderId != null) {
			if (parentFolder == null || parentFolder.getType() != Waypoint.Type.FOLDER) {
				return false;
			}
			for (ListEntry entry : draggedEntries) {
				Waypoint waypoint = entry.waypoint;
				if (waypoint == null) {
					continue;
				}
				String id = waypoint.getId();
				String groupId = WaypointsClient.waypointManager.getGroupIdForWaypoint(id);
				if (groupId != null) {
					WaypointsClient.waypointManager.removeWaypointFromGroup(id);
					changed = true;
				}
				String folderId = WaypointsClient.waypointManager.getFolderIdForWaypoint(id);
				if (folderId != null && !folderId.equals(parentFolderId)) {
					WaypointsClient.waypointManager.removeWaypointFromFolder(id);
					changed = true;
				}
				folderId = WaypointsClient.waypointManager.getFolderIdForWaypoint(id);
				if (!parentFolderId.equals(folderId)) {
					changed |= WaypointsClient.waypointManager.addMemberToFolder(parentFolder, waypoint);
				}
			}
			String anchorId = WaypointListDragRules.lastFolderAnchorId(WaypointsClient.waypointManager, parentFolderId, movingIds);
			if (anchorId != null) {
				for (ListEntry entry : draggedEntries) {
					if (entry == null || entry.waypoint == null) continue;
					String id = entry.waypoint.getId();
					WaypointsClient.waypointManager.moveFolderMemberAfter(parentFolderId, id, anchorId);
					anchorId = id;
				}
			}
		} else {
			for (ListEntry entry : draggedEntries) {
				Waypoint waypoint = entry.waypoint;
				if (waypoint == null) {
					continue;
				}
				String id = waypoint.getId();
				String groupId = WaypointsClient.waypointManager.getGroupIdForWaypoint(id);
				if (groupId != null) {
					WaypointsClient.waypointManager.removeWaypointFromGroup(id);
					changed = true;
				}
				String folderId = WaypointsClient.waypointManager.getFolderIdForWaypoint(id);
				if (folderId != null) {
					WaypointsClient.waypointManager.removeWaypointFromFolder(id);
					changed = true;
				}
			}
		String anchorId = WaypointListDragRules.lastRootAnchorId(WaypointsClient.waypointManager, movingIds);
			if (anchorId != null) {
				for (ListEntry entry : draggedEntries) {
					if (entry == null || entry.waypoint == null) continue;
					String id = entry.waypoint.getId();
					changed |= WaypointsClient.waypointManager.moveWaypointAfter(id, anchorId);
					anchorId = id;
				}
			}
		}

		if (changed) {
			WaypointListSingleDropActions.finishSuccessfulDrop(screen, before);
		}
		return changed;
	}
}







