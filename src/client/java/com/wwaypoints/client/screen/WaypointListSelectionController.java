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
				WaypointListFoldActions.toggleRow(screen, entry);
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
		if (!screen.searchEditIds.isEmpty()) WaypointListSearchListModel.onSearchChanged(screen);
		screen.multiSelectedIds.clear();
		screen.multiSelectedIds.addAll(selectAllIds(
			screen.listEntries, screen.isSearchActive(), screen.filteredIds));
		promoteSingleSelectionUnlessDrafting(screen);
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

	/** Runs when a player's fold starts, without the closing rows, and again when those rows are gone. */
	static void reconcileAfterFold(WaypointListScreen screen, List<ListEntry> remaining) {
		if (screen.selected != null && !isSelectable(screen, remaining, screen.selected.getId(), screen.isSearchActive())) {
			UiInlineNumberInput.finishFocused(screen);
		}
		reconcileVisibleSelection(screen, remaining, true);
	}

	/** Closing rows stay in the list while they animate. */
	static List<ListEntry> rowsOutsideClosed(List<ListEntry> entries, Set<String> closedIds) {
		List<ListEntry> visible = new ArrayList<>();
		int closedIndent = Integer.MAX_VALUE;
		for (ListEntry entry : entries) {
			if (entry.indent > closedIndent) continue;
			boolean closed = (entry.folderHeader || entry.groupHeader) && closedIds.contains(entry.waypoint.getId());
			closedIndent = closed ? entry.indent : Integer.MAX_VALUE;
			visible.add(entry);
		}
		return visible;
	}

	static void reconcileVisibleSelection(WaypointListScreen screen) {
		reconcileVisibleSelection(screen, screen.listEntries, false);
	}

	/** With {@code keepDraft}, a row marked beside an unfinished new waypoint does not replace it. */
	private static void reconcileVisibleSelection(WaypointListScreen screen, List<ListEntry> entries, boolean keepDraft) {
		if (screen.selected == null && screen.multiSelectedIds.isEmpty()) return;
		boolean searchActive = screen.isSearchActive();
		List<String> visibleMulti = visibleSelectedIdsInListOrder(
			screen.multiSelectedIds, entries, searchActive, screen.filteredIds);
		boolean multiChanged = visibleMulti.size() != screen.multiSelectedIds.size();
		if (multiChanged) {
			screen.multiSelectedIds.clear();
			screen.multiSelectedIds.addAll(visibleMulti);
		}

		String selectedId = screen.selected != null ? screen.selected.getId() : null;
		if (selectedId != null && !isSelectable(screen, entries, selectedId, searchActive)) {
			if (visibleMulti.isEmpty()) {
				screen.enterCreateMode(false);
				return;
			}
			Waypoint replacement = WaypointsClient.waypointManager.getById(visibleMulti.get(0));
			if (replacement != null) screen.selectWaypoint(replacement);
		} else if (selectedId != null) {
			Waypoint live = WaypointsClient.waypointManager.getById(selectedId);
			if (live != screen.selected) screen.selectWaypoint(live);
		}

		if (screen.multiSelectedIds.size() == 1 && !(keepDraft && WaypointListCreateActions.searchWouldDiscardDraft(screen))) {
			if (promoteSingleSelection(screen)) return;
			multiChanged = true;
		}
		if (multiChanged) screen.updateActionButtons();
	}

	/** One marked row is an ordinary selection, so the editor shows the row that actions will use. */
	private static boolean promoteSingleSelection(WaypointListScreen screen) {
		if (screen.multiSelectedIds.size() != 1) return false;
		String onlyId = screen.multiSelectedIds.iterator().next();
		Waypoint only = WaypointsClient.waypointManager.getById(onlyId);
		screen.multiSelectedIds.clear();
		if (only == null || screen.selected != null && onlyId.equals(screen.selected.getId())) return false;
		screen.selectWaypoint(only);
		return true;
	}

	/** An unfinished new waypoint keeps its text. The row stays marked beside it. */
	static void promoteSingleSelectionUnlessDrafting(WaypointListScreen screen) {
		if (!WaypointListCreateActions.searchWouldDiscardDraft(screen)) promoteSingleSelection(screen);
	}

	private static boolean isSelectable(WaypointListScreen screen, List<ListEntry> entries, String id, boolean searchActive) {
		if (searchActive && !screen.filteredIds.contains(id)) return false;
		for (ListEntry entry : entries) {
			if (entry.waypoint != null && id.equals(entry.waypoint.getId())) return true;
		}
		return false;
	}

	static void setPassiveSelectedId(WaypointListScreen screen, String waypointId) {
		screen.passiveSelectedId = (waypointId != null && !waypointId.isBlank()) ? waypointId : null;
	}

	static boolean canAddToMultiSelection(Waypoint candidate) {
		return candidate != null;
	}
}







