package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;

import java.util.ArrayList;
import java.util.List;

final class WaypointListDragCollapseController {
	private WaypointListDragCollapseController() {
	}

	static void clearDragSelection(WaypointListScreen screen) {
		screen.dragSelectionOrderedIds.clear();
		screen.dragSelectionIds.clear();
		screen.dragSelectionHasFolder = false;
		screen.dragSelectionHasGroup = false;
		screen.dragSelectionHasLeaf = false;
		screen.dragSelectionMixedContainers = false;
		screen.dragSelectionGroupId = null;
		screen.dragSelectionFolderId = null;
		screen.dragSelectionMinIndent = 0;
		screen.dragSelectionInvalid = false;
	}

	static boolean wasFolderOpenForDrag(WaypointListScreen screen, String folderId) {
		if (folderId == null) {
			return false;
		}
		return !screen.foldedFolderIds.contains(folderId) && !screen.closingFolderIds.contains(folderId);
	}

	static boolean wasGroupOpenForDrag(WaypointListScreen screen, String groupId) {
		if (groupId == null) {
			return false;
		}
		return !screen.foldedGroupIds.contains(groupId) && !screen.closingGroupIds.contains(groupId);
	}

	static void beginDragCollapseForSelection(WaypointListScreen screen) {
		screen.dragPriorFolderOpen.clear();
		screen.dragPriorGroupOpen.clear();
		screen.dragCollapsedFolderIds.clear();
		screen.dragCollapsedGroupIds.clear();
		if (screen.draggingEntry == null || screen.draggingEntry.waypoint == null) {
			return;
		}
		List<ListEntry> dragEntries = screen.dragSelectionIds.size() > 1 ? screen.getMultiDragEntriesInListOrder() : List.of(screen.draggingEntry);
		boolean needsRebuild = false;
		for (ListEntry entry : dragEntries) {
			if (entry == null || entry.waypoint == null) {
				continue;
			}
			String id = entry.waypoint.getId();
			if (entry.waypoint.getType() == Waypoint.Type.FOLDER) {
				boolean wasOpen = wasFolderOpenForDrag(screen, id);
				screen.dragPriorFolderOpen.put(id, wasOpen);
				screen.dragCollapsedFolderIds.add(id);
				screen.foldedFolderIds.add(id);
				screen.closingFolderIds.remove(id);
				screen.folderAnimTargets.remove(id);
				screen.folderAnimProgress.put(id, 0.0f);
				needsRebuild |= wasOpen;
			} else if (entry.waypoint.getType() == Waypoint.Type.GROUP) {
				boolean wasOpen = wasGroupOpenForDrag(screen, id);
				screen.dragPriorGroupOpen.put(id, wasOpen);
				screen.dragCollapsedGroupIds.add(id);
				screen.foldedGroupIds.add(id);
				screen.closingGroupIds.remove(id);
				screen.groupAnimTargets.remove(id);
				screen.groupAnimProgress.put(id, 0.0f);
				needsRebuild |= wasOpen;
			}
		}
		if (needsRebuild) {
			screen.applySearchFilter();
			screen.rebuildList();
			screen.updateActionButtons();
		}
	}

	static void restoreDragCollapsedContainers(WaypointListScreen screen) {
		if (screen.dragCollapsedFolderIds.isEmpty() && screen.dragCollapsedGroupIds.isEmpty()) {
			return;
		}
		boolean needsRebuild = false;
		for (String id : new ArrayList<>(screen.dragCollapsedFolderIds)) {
			boolean shouldOpen = screen.dragPriorFolderOpen.getOrDefault(id, false);
			screen.closingFolderIds.remove(id);
			if (shouldOpen) {
				screen.foldedFolderIds.remove(id);
				screen.setFolderAnimTarget(id, true);
				needsRebuild = true;
			} else {
				screen.foldedFolderIds.add(id);
			}
		}
		for (String id : new ArrayList<>(screen.dragCollapsedGroupIds)) {
			boolean shouldOpen = screen.dragPriorGroupOpen.getOrDefault(id, false);
			screen.closingGroupIds.remove(id);
			if (shouldOpen) {
				screen.foldedGroupIds.remove(id);
				screen.setGroupAnimTarget(id, true);
				needsRebuild = true;
			} else {
				screen.foldedGroupIds.add(id);
			}
		}
		screen.dragPriorFolderOpen.clear();
		screen.dragPriorGroupOpen.clear();
		screen.dragCollapsedFolderIds.clear();
		screen.dragCollapsedGroupIds.clear();
		if (needsRebuild) {
			screen.applySearchFilter();
			screen.rebuildList();
			screen.updateActionButtons();
		}
	}

	static void captureDragSelection(WaypointListScreen screen) {
		clearDragSelection(screen);
		WaypointDragSelectionModel.Selection selection = WaypointDragSelectionModel.capture(screen.draggingEntry, screen.multiSelectedIds, screen.listEntries);
		screen.dragSelectionOrderedIds.addAll(selection.orderedIds());
		screen.dragSelectionIds.addAll(selection.ids());
		screen.dragSelectionHasFolder = selection.hasFolder();
		screen.dragSelectionHasGroup = selection.hasGroup();
		screen.dragSelectionHasLeaf = selection.hasLeaf();
		screen.dragSelectionMixedContainers = selection.mixedContainers();
		screen.dragSelectionGroupId = selection.groupId();
		screen.dragSelectionFolderId = selection.folderId();
		screen.dragSelectionMinIndent = selection.minIndent();
		screen.dragSelectionInvalid = selection.invalid() || screen.listEntries.stream().anyMatch(entry ->
			entry != null
				&& entry.waypoint != null
				&& selection.ids().contains(entry.waypoint.getId())
				&& WaypointListDragRules.isFixedDeathsFolder(entry, screen::isDeathsFolderId)
		);
	}

	static DropTarget resolveEmptySpaceDropTargetForDrag(WaypointListScreen screen) {
		if (screen.draggingEntry == null || screen.draggingEntry.waypoint == null || screen.listEntries.isEmpty()) {
			return null;
		}
		boolean multiDragging = screen.draggingActive && screen.dragSelectionIds.size() > 1;
		java.util.Set<String> movingIds = WaypointDragSelectionModel.movingIdsForEmptySpaceDrop(multiDragging, screen.dragSelectionIds, screen.draggingEntry);
		return WaypointListHitGeometry.emptySpaceDropTarget(screen.listEntries, movingIds);
	}
}







