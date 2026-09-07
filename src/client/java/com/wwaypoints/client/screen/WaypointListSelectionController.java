package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class WaypointListSelectionController {
	private WaypointListSelectionController() {
	}

	static boolean onListEntryClick(WaypointListScreen screen, ListEntry entry, double mouseX) {
		screen.pendingMultiSelectClick = false;
		screen.pendingMultiSelectId = null;
		if (entry != null && (entry.groupHeader || entry.folderHeader) && entry.waypoint != null) {
			int indentPixels = entry.indent * 14;
			int foldX0 = screen.listLeft + screen.listInnerPadding + indentPixels;
			int foldW = entry.folderHeader ? WaypointListScreen.FOLDER_FOLD_BUTTON_W : WaypointListScreen.GROUP_FOLD_BUTTON_W;
			if (mouseX >= foldX0 && mouseX <= foldX0 + foldW) {
				if (screen.isSearchActive()) {
					return false;
				}
				if (WaypointListRules.isHiddenInList(entry.waypoint)) {
					return false;
				}
				String id = entry.waypoint.getId();
				if (entry.folderHeader) {
					boolean wasFolded = screen.foldedFolderIds.contains(id);
					if (wasFolded) {
						screen.foldedFolderIds.remove(id);
						screen.closingFolderIds.remove(id);
						screen.persistFoldedFoldersForCurrentContext();
						screen.setFolderAnimTarget(id, true);
						screen.applySearchFilter();
						screen.rebuildList();
						screen.updateActionButtons();
					} else {
						screen.closingFolderIds.add(id);
						screen.setFolderAnimTarget(id, false);
					}
					WaypointsClient.saveWaypoints();
				} else {
					boolean wasFolded = screen.foldedGroupIds.contains(id);
					if (wasFolded) {
						screen.foldedGroupIds.remove(id);
						screen.closingGroupIds.remove(id);
						screen.persistFoldedGroupsForCurrentContext();
						screen.setGroupAnimTarget(id, true);
						screen.applySearchFilter();
						screen.rebuildList();
						screen.updateActionButtons();
					} else {
						screen.closingGroupIds.add(id);
						screen.setGroupAnimTarget(id, false);
					}
					WaypointsClient.saveWaypoints();
				}
				return false;
			}
		}
		Waypoint waypoint = entry.waypoint;
		boolean shift = UiInputUtil.isShiftDown();
		if (shift) {
			if (waypoint != null) {
				if (isWaypointSelected(screen, waypoint)) {
					shiftDeselect(screen, waypoint);
					return false;
				}
				if (screen.selected != null && screen.multiSelectedIds.isEmpty()) {
					screen.multiSelectedIds.add(screen.selected.getId());
				}
				if (!canAddToMultiSelection(waypoint)) {
					return false;
				}
				if (!screen.multiSelectedIds.contains(waypoint.getId())) {
					screen.multiSelectedIds.add(waypoint.getId());
				}
				screen.updateActionButtons();
				screen.rebuildList();
			}
			return false;
		}
		if (waypoint != null && screen.multiSelectedIds.size() > 1 && screen.multiSelectedIds.contains(waypoint.getId())) {
			screen.pendingMultiSelectClick = true;
			screen.pendingMultiSelectId = waypoint.getId();
			screen.selectWaypoint(waypoint);
			return true;
		}
		clearMultiSelection(screen);
		screen.selectWaypoint(waypoint);
		return true;
	}

	static boolean isWaypointSelected(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null || waypoint.getId() == null) {
			return false;
		}
		return (screen.selected != null && waypoint.getId().equals(screen.selected.getId())) || screen.multiSelectedIds.contains(waypoint.getId());
	}

	static void shiftDeselect(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null || waypoint.getId() == null) {
			return;
		}
		String removedId = waypoint.getId();
		boolean wasPrimary = screen.selected != null && removedId.equals(screen.selected.getId());
		screen.multiSelectedIds.remove(removedId);
		if (screen.multiSelectedIds.isEmpty()) {
			if (wasPrimary) {
				screen.selected = null;
				screen.selectedSnapshot = null;
				screen.enterCreateMode(false);
			}
			screen.updateActionButtons();
			screen.rebuildList();
			return;
		}
		List<Waypoint> remaining = WaypointMultiActionService.selectedWaypoints(
			screen.multiSelectedIds, WaypointsClient.waypointManager, screen.listEntries);
		if (remaining.size() == 1) {
			screen.multiSelectedIds.clear();
			screen.selectWaypoint(remaining.get(0));
			screen.updateActionButtons();
			screen.rebuildList();
			return;
		}
		if (wasPrimary || screen.selected == null || !screen.multiSelectedIds.contains(screen.selected.getId())) {
			screen.selectWaypoint(remaining.get(0));
		}
		screen.updateActionButtons();
		screen.rebuildList();
	}

	static void toggleMultiSelect(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null) {
			return;
		}
		String id = waypoint.getId();
		if (screen.multiSelectedIds.contains(id)) {
			screen.multiSelectedIds.remove(id);
		} else {
			if (!canAddToMultiSelection(waypoint)) {
				return;
			}
			screen.multiSelectedIds.add(id);
		}
		screen.updateActionButtons();
		screen.rebuildList();
	}

	static void clearMultiSelection(WaypointListScreen screen) {
		if (screen.multiSelectedIds.isEmpty()) {
			return;
		}
		screen.multiSelectedIds.clear();
		screen.updateActionButtons();
		screen.rebuildList();
	}

	static void selectAllInScope(WaypointListScreen screen) {
		if (screen.listEntries.isEmpty()) {
			return;
		}
		screen.multiSelectedIds.clear();
		screen.multiSelectedIds.addAll(selectAllIds(
			screen.listEntries, screen.isSearchActive(), screen.filteredIds));
		screen.updateActionButtons();
		screen.rebuildList();
	}

	static List<String> selectAllIds(List<ListEntry> entries, boolean searchActive, Set<String> filteredIds) {
		return selectableIdsInListOrder(entries, searchActive, filteredIds);
	}

	private static List<String> selectableIdsInListOrder(List<ListEntry> entries, boolean searchActive, Set<String> filteredIds) {
		List<String> selectable = new ArrayList<>();
		if (entries == null || entries.isEmpty()) return selectable;
		for (ListEntry entry : entries) {
			if (entry == null || entry.waypoint == null || entry.waypoint.getId() == null) continue;
			String id = entry.waypoint.getId();
			if (searchActive && (filteredIds == null || !filteredIds.contains(id))) continue;
			selectable.add(id);
		}
		return selectable;
	}

	static List<String> visibleSelectedIdsInListOrder(
		Set<String> selectedIds,
		List<ListEntry> entries,
		boolean searchActive,
		Set<String> filteredIds
	) {
		List<String> visible = new ArrayList<>();
		if (selectedIds == null || selectedIds.isEmpty()) return visible;
		Set<String> emitted = new HashSet<>();
		for (String id : selectableIdsInListOrder(entries, searchActive, filteredIds)) {
			if (selectedIds.contains(id) && emitted.add(id)) visible.add(id);
		}
		return visible;
	}

	static void reconcileVisibleSelection(WaypointListScreen screen) {
		boolean searchActive = screen.isSearchActive();
		List<String> visibleIds = selectableIdsInListOrder(screen.listEntries, searchActive, screen.filteredIds);
		List<String> visibleMulti = visibleSelectedIdsInListOrder(
			screen.multiSelectedIds, screen.listEntries, searchActive, screen.filteredIds);
		boolean multiChanged = visibleMulti.size() != screen.multiSelectedIds.size();
		if (multiChanged) {
			screen.multiSelectedIds.clear();
			screen.multiSelectedIds.addAll(visibleMulti);
		}

		String selectedId = screen.selected != null ? screen.selected.getId() : null;
		boolean selectedVisible = selectedId == null || visibleIds.contains(selectedId);
		if (!selectedVisible) {
			if (visibleMulti.isEmpty()) {
				screen.enterCreateMode(false);
				return;
			}
			Waypoint replacement = WaypointsClient.waypointManager.getById(visibleMulti.get(0));
			if (replacement != null) screen.selectWaypoint(replacement);
		}

		if (screen.multiSelectedIds.size() == 1) {
			String onlyId = screen.multiSelectedIds.iterator().next();
			Waypoint only = WaypointsClient.waypointManager.getById(onlyId);
			screen.multiSelectedIds.clear();
			if (only != null && (screen.selected == null || !onlyId.equals(screen.selected.getId()))) {
				screen.selectWaypoint(only);
				return;
			}
			multiChanged = true;
		}
		if (multiChanged) screen.updateActionButtons();
	}

	static void setPassiveSelectedId(WaypointListScreen screen, String waypointId) {
		screen.passiveSelectedId = (waypointId != null && !waypointId.isBlank()) ? waypointId : null;
	}

	static boolean canAddToMultiSelection(Waypoint candidate) {
		return candidate != null;
	}
}







