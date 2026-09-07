package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboardSelectionService;

import java.util.List;

final class WaypointListClipboardDimensionActions {
	private WaypointListClipboardDimensionActions() {
	}

	static List<Waypoint> currentSelection(WaypointListScreen screen) {
		return WaypointClipboardActions.currentSelection(
			!screen.multiSelectedIds.isEmpty(),
			WaypointMultiActionService.selectedWaypoints(screen.multiSelectedIds, WaypointsClient.waypointManager, screen.listEntries),
			screen.selected
		);
	}

	static WaypointClipboardSelectionService.Payload buildClipboardPayload(WaypointListScreen screen) {
		if (screen.minecraftClient() == null) {
			return null;
		}
		List<Waypoint> selection = currentSelection(screen);
		if (selection.isEmpty()) {
			return null;
		}
		return WaypointClipboardActions.buildPayload(selection, WaypointsClient.waypointManager);
	}

	static boolean copySelectionToClipboard(WaypointListScreen screen) {
		return WaypointClipboardActions.copySelectionToClipboard(
			screen.minecraftClient(),
			buildClipboardPayload(screen),
			() -> clearPendingCutClipboard(screen),
			screen::showStatusToast
		);
	}

	static boolean cutSelectionToClipboard(WaypointListScreen screen) {
		List<Waypoint> selection = currentSelection(screen);
		if (selection.isEmpty()) {
			return false;
		}
		List<Waypoint> expanded = WaypointListDeleteActions.expandSelectionForDeletion(selection);
		WaypointListMutationPolicy.Decision permission = WaypointListMutationPolicy.canCut(
			WaypointsClient.waypointManager, expanded);
		if (!permission.allowed()) {
			screen.showStatusToast(permission.reason());
			return false;
		}
		return WaypointClipboardActions.cutSelectionToClipboard(
			screen.minecraftClient(),
			selection,
			expanded,
			() -> buildClipboardPayload(screen),
			() -> clearPendingCutClipboard(screen),
			toDelete -> WaypointListDeleteActions.deleteSelectionInternal(screen, toDelete),
			screen::showStatusToast
		);
	}

	static void clearPendingCutClipboard(WaypointListScreen screen) {
		screen.pendingCutClipboard = null;
		screen.pendingCutIds.clear();
	}

	static void copySelectedCoordsToClipboard(WaypointListScreen screen) {
		WaypointClipboardCoordinateActions.copySelectedCoords(
			screen.minecraftClient(),
			screen.selected,
			screen.multiSelectedIds.size(),
			screen::readPosFromFields,
			WaypointsClient.waypointManager,
			screen::showStatusToast
		);
	}

	static boolean tryPasteCoordsIntoCreateDraftFromClipboard(WaypointListScreen screen) {
		return WaypointClipboardCoordinateActions.pasteIntoCreateDraft(
			screen.minecraftClient(),
			screen.selected,
			screen.nameField,
			screen.xField,
			screen.yField,
			screen.zField,
			WaypointsClient.waypointManager,
			value -> screen.suppressFieldUpdates = value,
			screen::updateActionButtons,
			screen::showStatusToast
		);
	}

	static boolean tryPasteCoordsIntoSelectedNormalFromClipboard(WaypointListScreen screen) {
		return WaypointClipboardCoordinateActions.pasteIntoSelectedNormal(
			screen.minecraftClient(),
			screen.selected,
			screen.multiSelectedIds.size(),
			screen::isSelectedLockedIncludingContainers,
			() -> screen.lockedEditTooltip().getString(),
			screen.nameField,
			screen.xField,
			screen.yField,
			screen.zField,
			WaypointsClient.waypointManager,
			() -> screen.pushUndoStateForEditIfNeeded("paste-coords"),
			screen::markDirty,
			value -> screen.suppressFieldUpdates = value,
			screen::updateActionButtons,
			screen::rebuildList,
			screen::showStatusToast
		);
	}

	static boolean tryPasteImportFromClipboard(WaypointListScreen screen) {
		return WaypointClipboardImportActions.tryPasteImportFromClipboard(screen);
	}

	static DimensionOption getMenuDimensionForActions(WaypointListScreen screen) {
		if (screen.menuDimension != null) {
			return screen.menuDimension;
		}
		return DimensionOption.fromDimensionId(WaypointsClient.getActiveDimensionId());
	}

	static DimensionOption conversionTargetForWaypoint(WaypointListScreen screen, Waypoint waypoint) {
		return WaypointDimensionCopyService.conversionTargetForWaypoint(
			waypoint,
			DimensionOption.fromDimensionId(WaypointsClient.getCurrentDimensionId()),
			getMenuDimensionForActions(screen)
		);
	}

	static String conversionLabelForWaypoint(WaypointListScreen screen, Waypoint waypoint) {
		return WaypointDimensionCopyService.conversionLabelForWaypoint(
			waypoint,
			DimensionOption.fromDimensionId(WaypointsClient.getCurrentDimensionId()),
			getMenuDimensionForActions(screen)
		);
	}

	static String copyWaypointToConvertedDimension(WaypointListScreen screen, Waypoint waypoint, DimensionOption targetDimension) {
		return WaypointDimensionCopyService.copyWaypointToConvertedDimension(
			waypoint,
			targetDimension,
			WaypointsClient.waypointManager,
			WaypointsClient.getCurrentWorldId(),
			screen::showStatusToast
		);
	}

	static void copyWaypointToConvertedDimensionAndNavigate(WaypointListScreen screen, Waypoint waypoint, DimensionOption targetDimension) {
		String convertedId = copyWaypointToConvertedDimension(screen, waypoint, targetDimension);
		if (convertedId == null) return;
		screen.menuDimension = targetDimension;
		WaypointsClient.setWaypointMenuDimensionOverride(targetDimension.dimensionId);
		if (screen.dimensionButton != null) screen.dimensionButton.setValue(targetDimension);
		screen.contextMenuOpen = false;
		screen.loadFoldedGroupsForCurrentContext();
		screen.loadFoldedFoldersForCurrentContext();
		screen.navState = WaypointsClient.getWaypointMenuNavigationForCurrentContext();
		if (screen.backButton != null) screen.backButton.active = screen.navState != null && screen.navState.canGoBack();
		screen.updateFolderToggleButtonState();
		screen.listScroll = 0.0;
		screen.detailsScroll = 0.0;
		screen.clearMultiSelection();
		screen.selected = null;
		screen.selectedSnapshot = null;
		screen.dirty = false;
		screen.enterCreateMode(true);
		screen.applySearchFilter();
		screen.rebuildList();
		screen.updateActionButtons();
		screen.lastDimConvertHighlightAtMs = System.currentTimeMillis();
		screen.lastDimConvertHighlightId = convertedId;
	}
}







