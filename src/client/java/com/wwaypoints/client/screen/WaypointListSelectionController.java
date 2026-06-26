package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import java.util.List;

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
					return true;
				}
				if (WaypointListRules.isHiddenInList(entry.waypoint)) {
					return true;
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
				return true;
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
		List<Waypoint> remaining = WaypointMultiActionService.selectedWaypoints(screen.multiSelectedIds, WaypointsClient.waypointManager);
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
		for (ListEntry entry : screen.listEntries) {
			if (entry == null || entry.waypoint == null) {
				continue;
			}
			screen.multiSelectedIds.add(entry.waypoint.getId());
		}
		screen.updateActionButtons();
		screen.rebuildList();
	}

	static void setPassiveSelectedId(WaypointListScreen screen, String waypointId) {
		screen.passiveSelectedId = (waypointId != null && !waypointId.isBlank()) ? waypointId : null;
	}

	static boolean canAddToMultiSelection(Waypoint candidate) {
		return candidate != null;
	}
}







