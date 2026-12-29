package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;

import java.util.List;

final class WaypointListFieldChangeController {
	private WaypointListFieldChangeController() {
	}

	static void onNameFieldChanged(WaypointListScreen screen, String value) {
		if (screen.suppressFieldUpdates || WaypointListTickController.refreshIfSelectionReplaced(screen)) {
			return;
		}
		// EditBox can notify twice for setValue, including the old text after a synchronous selection change.
		if (screen.nameField != null && !java.util.Objects.equals(screen.nameField.getValue(), value)) return;
		List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && screen.currentBulkEditCollection() != null) {
			applyBulkNameFieldChange(screen, value, bulkSelection);
			return;
		}
		if (screen.selected == null && value != null && !value.isBlank()) {
			screen.createDraftTextTouched = true;
		}
		if (screen.selected != null) {
			applySelectedNameFieldChange(screen, value);
		}
		screen.updateActionButtons();
	}

	private static void applyBulkNameFieldChange(WaypointListScreen screen, String value, List<Waypoint> bulkSelection) {
		String nextName = value != null ? value.trim() : "";
		if (screen.isCurrentEditLocked() || bulkSelection.stream().anyMatch(waypoint ->
			com.wwaypoints.client.sharing.PartyPersonalFolderService.isCurrentPartyPersonalFolder(
				WaypointsClient.waypointManager, waypoint))) {
			WaypointListDetailsStateController.syncBulkNameField(screen);
			screen.updateActionButtons();
			return;
		}
		boolean changed = false;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null) {
				continue;
			}
			String priorName = waypoint.getName() != null ? waypoint.getName() : "";
			if (!nextName.equals(priorName)) {
				changed = true;
				break;
			}
		}
		if (changed) {
			screen.pushUndoStateForEditIfNeeded("bulk-name");
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null) {
					continue;
				}
				waypoint.setName(nextName);
				if (waypoint.getType() == Waypoint.Type.CLUMP) {
					WaypointsClient.waypointManager.markClumpDisplayNamesDirty();
				}
			}
			screen.markDirty();
			refreshListAfterNameEditIfNeeded(screen);
		}
		screen.updateActionButtons();
	}

	private static void applySelectedNameFieldChange(WaypointListScreen screen, String value) {
		String nextName = value != null ? value.trim() : "";
		String priorName = screen.selected.getName() != null ? screen.selected.getName() : "";
		if (screen.isSelectedLockedIncludingContainers()
			|| com.wwaypoints.client.sharing.PartyPersonalFolderService.isCurrentPartyPersonalFolder(
				WaypointsClient.waypointManager, screen.selected)) {
			if (screen.nameField != null && !java.util.Objects.equals(value, priorName)) {
				screen.suppressFieldUpdates = true;
				screen.nameField.setValue(priorName);
				screen.suppressFieldUpdates = false;
			}
			screen.updateActionButtons();
			return;
		}
		if (nextName.equals(priorName)) return;
		screen.pushUndoStateForEditIfNeeded("name");
		screen.selected.setName(nextName);
		if (screen.selected.getType() == Waypoint.Type.CLUMP) {
			WaypointsClient.waypointManager.markClumpDisplayNamesDirty();
		}
		screen.markDirty();
		refreshListAfterNameEditIfNeeded(screen);
	}

	static void refreshListAfterNameEditIfNeeded(WaypointListScreen screen) {
		if (WaypointListSearchListModel.shouldRefreshAfterNameEdit(screen.currentSortOrder(), screen.searchBox != null ? screen.searchBox.getValue() : null)) {
			WaypointListSearchListModel.refreshEditedRows(screen);
		}
	}

	static void onCoordsChanged(WaypointListScreen screen) {
		if (screen.suppressFieldUpdates || WaypointListTickController.refreshIfSelectionReplaced(screen)) {
			return;
		}
		if (screen.selected == null) {
			boolean anyCoords = (screen.xField != null && !screen.xField.getValue().isBlank())
				|| (screen.yField != null && !screen.yField.getValue().isBlank())
				|| (screen.zField != null && !screen.zField.getValue().isBlank());
			if (anyCoords) {
				screen.createDraftTextTouched = true;
			}
			screen.updateActionButtons();
			return;
		}
		if (screen.selected == null || screen.selected.getType() != Waypoint.Type.NORMAL) {
			screen.updateActionButtons();
			return;
		}
		if (screen.isSelectedLockedIncludingContainers()) {
			screen.suppressFieldUpdates = true;
			if (screen.xField != null) screen.xField.setValue(Integer.toString(screen.selected.getX()));
			if (screen.yField != null) screen.yField.setValue(screen.selected.isDynamicY() ? screen.selected.getDynamicYLabel() : Integer.toString(screen.selected.getY()));
			if (screen.zField != null) screen.zField.setValue(Integer.toString(screen.selected.getZ()));
			screen.coordinateEdits.filled(WaypointCoordinateEdits.Text.of(screen.selected));
			screen.suppressFieldUpdates = false;
			screen.updateActionButtons();
			return;
		}

		followUntypedCoordinates(screen);
		boolean dynamicY = WaypointListCoordinateFields.isDynamicYValue(screen.yField);
		double dynamicYOffset = dynamicY ? WaypointListCoordinateFields.dynamicYOffset(screen.yField) : 0.0;
		BlockPos newPos = screen.readPosFromFields();
		if (newPos == null) {
			screen.updateActionButtons();
			return;
		}

		Waypoint occupied = WaypointsClient.waypointManager.getWaypointAt(newPos);
		if (occupied != null && !occupied.getId().equals(screen.selected.getId())) {
			screen.updateActionButtons();
			return;
		}

		if (!newPos.equals(screen.selected.getPosition()) || screen.selected.isDynamicY() != dynamicY || Double.compare(screen.selected.getDynamicYOffset(), dynamicYOffset) != 0) {
			screen.pushUndoStateForEditIfNeeded("coords");
			screen.selected.setPosition(newPos);
			screen.selected.setDynamicY(dynamicY);
			screen.selected.setDynamicYOffset(dynamicYOffset);
			screen.markDirty();
			if (screen.isSearchActive()) WaypointListSearchListModel.refreshEditedRows(screen);
		}
		screen.updateActionButtons();
	}

	private static void followUntypedCoordinates(WaypointListScreen screen) {
		if (screen.xField == null || screen.yField == null || screen.zField == null) return;
		var shown = new WaypointCoordinateEdits.Text(screen.xField.getValue(), screen.yField.getValue(), screen.zField.getValue());
		var next = screen.coordinateEdits.resolve(shown, screen.selected);
		if (next.equals(shown)) return;
		screen.suppressFieldUpdates = true;
		if (!next.x().equals(shown.x())) screen.xField.setValue(next.x());
		if (!next.y().equals(shown.y())) screen.yField.setValue(next.y());
		if (!next.z().equals(shown.z())) screen.zField.setValue(next.z());
		screen.suppressFieldUpdates = false;
	}
}







