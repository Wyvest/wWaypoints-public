package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointDataRevision;

final class WaypointListUndoController {
	private WaypointListUndoController() {
	}

	static void pushUndoState(WaypointListScreen screen) {
		pushUndoState(screen, captureUndoState(screen));
	}

	static void pushUndoState(WaypointListScreen screen, UndoState state) {
		WaypointUndoStackModel.push(screen.undoStack, screen.redoStack, state, WaypointListScreen.UNDO_LIMIT);
	}

	static void pushUndoStateForEditIfNeeded(WaypointListScreen screen, String key) {
		WaypointUndoStackModel.EditCaptureState capture = WaypointUndoStackModel.updateEditCapture(screen.editUndoKey, screen.editUndoCaptured, key);
		screen.editUndoKey = capture.key();
		screen.editUndoCaptured = capture.captured();
		if (screen.editUndoCaptured) {
			return;
		}
		pushUndoState(screen);
		screen.editUndoCaptured = true;
	}

	static void undo(WaypointListScreen screen) {
		if (screen.undoStack.isEmpty()) {
			return;
		}
		if (!hasCurrentExternalRevision(screen.undoStack.peek())) {
			discardStaleHistory(screen);
			return;
		}
		UndoState state = WaypointUndoStackModel.undoTarget(screen.undoStack, screen.redoStack, captureUndoState(screen));
		if (state == null) {
			return;
		}
		restoreUndoState(screen, state);
		screen.editUndoCaptured = false;
	}

	static void redo(WaypointListScreen screen) {
		if (screen.redoStack.isEmpty()) {
			return;
		}
		if (!hasCurrentExternalRevision(screen.redoStack.peek())) {
			discardStaleHistory(screen);
			return;
		}
		UndoState state = WaypointUndoStackModel.redoTarget(screen.undoStack, screen.redoStack, captureUndoState(screen), WaypointListScreen.UNDO_LIMIT);
		if (state == null) {
			return;
		}
		restoreUndoState(screen, state);
		screen.editUndoCaptured = false;
	}

	static boolean hasCurrentExternalRevision(UndoState state) {
		return state != null && state.externalRevision == WaypointDataRevision.externalRevision();
	}

	private static void discardStaleHistory(WaypointListScreen screen) {
		screen.undoStack.clear();
		screen.redoStack.clear();
		WaypointUndoHistoryStore.persistCurrent(screen.undoStack, screen.redoStack);
		screen.showStatusToast("Undo history cleared because shared waypoints changed.");
	}

	static UndoState captureUndoState(WaypointListScreen screen) {
		String selectedId = screen.selected != null ? screen.selected.getId() : null;
		String search = screen.searchBox != null ? screen.searchBox.getValue() : "";
		return WaypointUndoSnapshotService.capture(
			WaypointsClient.waypointManager,
			selectedId,
			screen.multiSelectedIds,
			screen.listScroll,
			screen.detailsScroll,
			search
		);
	}

	static void restoreUndoState(WaypointListScreen screen, UndoState state) {
		if (state == null) {
			return;
		}
		screen.closeContextMenu();
		UiDropdown.closeAnyMenu();

		WaypointsClient.waypointManager.replaceAll(state.waypoints, state.clumpsById, state.groupsById, state.foldersById);
		WaypointsClient.saveWaypoints();

		screen.listScroll = state.listScroll;
		screen.detailsScroll = state.detailsScroll;
		if (screen.searchBox != null) {
			screen.searchBox.setValue(state.searchText != null ? state.searchText : "");
		}

		screen.applySearchFilter();
		screen.rebuildList();
		int contentHeight = screen.listEntries.isEmpty() ? 0 : (screen.listEntries.size() * screen.listSpacing - screen.listRowGap);
		screen.listScroll = screen.clampListScroll(screen.listScroll, contentHeight);

		screen.multiSelectedIds.clear();
		if (state.multiSelectedIds != null) {
			screen.multiSelectedIds.addAll(state.multiSelectedIds);
		}

		if (state.selectedId != null) {
			Waypoint wp = WaypointsClient.waypointManager.getById(state.selectedId);
			if (wp != null) {
				screen.selectWaypoint(wp);
			} else {
				screen.enterCreateMode(true);
			}
		} else {
			screen.enterCreateMode(true);
		}
		WaypointListSelectionController.reconcileVisibleSelection(screen);
		screen.updateActionButtons();
		screen.requestRefresh();
	}
}







