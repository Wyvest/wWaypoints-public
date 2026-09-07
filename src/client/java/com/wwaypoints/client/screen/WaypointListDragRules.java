package com.wwaypoints.client.screen;

import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

final class WaypointListDragRules {
	static final String READ_ONLY_FOLDER_MESSAGE = WaypointListMutationPolicy.READ_ONLY_FOLDER_MESSAGE;
	static final String PARTY_HOST_ACCESS_MESSAGE = WaypointListMutationPolicy.PARTY_HOST_ACCESS_MESSAGE;
	static final String SORTED_REORDER_MESSAGE = "Switch to Custom sort to reorder.";
	static final String FIXED_DEATHS_FOLDER_MESSAGE = "The Deaths folder has a fixed position.";

	static String sharedFolderPermissionReason(ListEntry target, boolean folderReorder,
		String readOnlyFolderId, Predicate<String> readOnlyMember) {
		if (folderReorder || target == null || target.waypoint == null || readOnlyFolderId == null) return null;
		return readOnlyFolderId.equals(target.waypoint.getId()) || readOnlyFolderId.equals(target.folderId)
			|| readOnlyMember.test(target.waypoint.getId())
			? READ_ONLY_FOLDER_MESSAGE : null;
	}
	private WaypointListDragRules() {
	}

	static boolean isFixedDeathsFolder(ListEntry entry, Predicate<String> deathsFolder) {
		return entry != null
			&& entry.folderHeader
			&& entry.waypoint != null
			&& deathsFolder != null
			&& deathsFolder.test(entry.waypoint.getId());
	}

	static String reorderInvalidReason(boolean customSort, boolean moveInto, boolean fixedDeathsDragged, boolean fixedDeathsTarget) {
		if (fixedDeathsDragged || fixedDeathsTarget) {
			return FIXED_DEATHS_FOLDER_MESSAGE;
		}
		return !customSort && !moveInto ? SORTED_REORDER_MESSAGE : null;
	}

	static boolean alreadyDirectlyInContainer(ListEntry container, String draggedGroupId, String draggedFolderId) {
		if (container == null || container.waypoint == null) {
			return false;
		}
		String containerId = container.waypoint.getId();
		if (container.groupHeader) {
			return containerId != null && containerId.equals(draggedGroupId);
		}
		if (container.folderHeader) {
			return draggedGroupId == null && containerId != null && containerId.equals(draggedFolderId);
		}
		return false;
	}

	static String invalidDropReason(
		boolean dragSelectionInvalid,
		boolean dragSelectionHasFolder,
		ListEntry dropTargetEntry,
		ListEntry draggingEntry,
		boolean multiDragging,
		List<ListEntry> multiDragEntries,
		Predicate<String> deathsFolder,
		Predicate<String> hopliteFolder,
		Predicate<Waypoint> allowedHopliteFolderMember,
		Predicate<Waypoint> hopliteWaypoint
	) {
		if (dragSelectionInvalid) {
			return "Not allowed.";
		}
		if (dragSelectionHasFolder) {
			return null;
		}
		if (dropTargetEntry == null || dropTargetEntry.waypoint == null) {
			return null;
		}
		if (draggingEntry == null || draggingEntry.waypoint == null) {
			return null;
		}
		boolean dragAnyDeath = false;
		boolean dragAllDeath = true;
		boolean dragAnyHopliteWaypoint = false;
		boolean dragAllAllowedHopliteFolderMember = true;
		boolean dragIsGroupOrFolder = false;
		List<ListEntry> dragEntries = multiDragging ? multiDragEntries : List.of(draggingEntry);
		for (ListEntry e : dragEntries) {
			if (e == null || e.waypoint == null) continue;
			boolean d = e.waypoint.isDeathWaypoint();
			boolean allowedHopliteMember = allowedHopliteFolderMember != null && allowedHopliteFolderMember.test(e.waypoint);
			boolean hoplite = hopliteWaypoint != null && hopliteWaypoint.test(e.waypoint);
			dragAnyDeath |= d;
			dragAllDeath &= d;
			dragAnyHopliteWaypoint |= hoplite;
			dragAllAllowedHopliteFolderMember &= allowedHopliteMember;
			if (e.waypoint.getType() == Waypoint.Type.GROUP || e.waypoint.getType() == Waypoint.Type.FOLDER) {
				dragIsGroupOrFolder = true;
			}
		}

		String dropFolderId = dropTargetEntry.folderHeader ? dropTargetEntry.waypoint.getId() : dropTargetEntry.folderId;
		String dropGroupId = dropTargetEntry.groupHeader ? dropTargetEntry.waypoint.getId() : dropTargetEntry.groupId;
		boolean dropIsDeaths = dropFolderId != null && deathsFolder.test(dropFolderId);
		boolean dropIsHoplite = dropFolderId != null && hopliteFolder != null && hopliteFolder.test(dropFolderId);

		if (dropIsDeaths) {
			if (!dragAllDeath || dragIsGroupOrFolder) {
				return "Deaths folder only holds death waypoints.";
			}
		} else if (dropIsHoplite) {
			if (!dragAllAllowedHopliteFolderMember || dragIsGroupOrFolder) {
				return "Hoplite folder only holds Hoplite waypoints.";
			}
		} else if (dragAnyDeath) {
			return "Death waypoints stay in the Deaths folder.";
		} else if (dropFolderId != null && dragAnyHopliteWaypoint) {
			return "Hoplite waypoints stay in the Hoplite folder.";
		}
		if (dragAnyDeath && dropGroupId != null) {
			return "Death waypoints cannot be grouped.";
		}
		return null;
	}

	static boolean moveIntoAllowed(
		ListEntry target,
		Waypoint dragged,
		boolean dragSelectionInvalid,
		boolean multiDragging,
		boolean dragSelectionHasLeaf,
		boolean dragSelectionHasGroup,
		boolean dragSelectionHasFolder
	) {
		if (target == null || dragged == null) {
			return false;
		}
		if (dragSelectionInvalid) {
			return false;
		}
		if (target.folderHeader) {
			if (multiDragging) {
				return !dragSelectionHasFolder;
			}
			return true;
		}
		if (target.groupHeader) {
			if (multiDragging) {
				return dragSelectionHasLeaf && !dragSelectionHasGroup && !dragSelectionHasFolder;
			}
			return dragged.getType() == Waypoint.Type.NORMAL || dragged.getType() == Waypoint.Type.CLUMP;
		}
		return false;
	}

	static String lastRootAnchorId(WaypointManager manager, Set<String> movingIds) {
		String anchorId = null;
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint == null) continue;
			String id = waypoint.getId();
			if (id == null || (movingIds != null && movingIds.contains(id))) {
				continue;
			}
			if (manager.getGroupIdForWaypoint(id) != null) {
				continue;
			}
			if (manager.getFolderIdForWaypoint(id) != null) {
				continue;
			}
			anchorId = id;
		}
		return anchorId;
	}

	static String lastFolderAnchorId(WaypointManager manager, String folderId, Set<String> movingIds) {
		if (folderId == null) {
			return null;
		}
		FolderData data = manager.getFolderData(folderId);
		if (data == null) {
			return null;
		}
		String anchorId = null;
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			if (movingIds != null && movingIds.contains(memberId)) {
				continue;
			}
			anchorId = memberId;
		}
		return anchorId;
	}
}







