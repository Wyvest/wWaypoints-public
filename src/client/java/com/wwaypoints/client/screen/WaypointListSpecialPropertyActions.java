package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import net.minecraft.network.chat.Component;

import java.util.List;

final class WaypointListSpecialPropertyActions {
	private WaypointListSpecialPropertyActions() {
	}

	static Component openClumpLabel(WaypointListScreen screen) {
		if (screen.isBulkEditActive()) {
			if (!screen.bulkSelectionAllType(Waypoint.Type.CLUMP)) {
				return WaypointListDisplayText.onOffLabel("Clump Edits", false);
			}
			if (screen.isCurrentEditLocked()) {
				return WaypointListDisplayText.onOffLabel("Clump Edits", false);
			}
			boolean open = screen.currentBulkEditSelection().stream().allMatch(waypoint -> WaypointsClient.waypointManager.isClumpOpen(waypoint.getId()));
			return WaypointListDisplayText.onOffLabel("Clump Edits", open);
		}
		if (screen.selected == null || screen.selected.getType() != Waypoint.Type.CLUMP) {
			return WaypointListDisplayText.onOffLabel("Clump Edits", false);
		}
		if (screen.isSelectedLockedIncludingContainers()) {
			return WaypointListDisplayText.onOffLabel("Clump Edits", false);
		}
		boolean open = WaypointsClient.waypointManager.isClumpOpen(screen.selected.getId());
		return WaypointListDisplayText.onOffLabel("Clump Edits", open);
	}

	static boolean isCurrentClumpOpen(WaypointListScreen screen) {
		if (screen.isBulkEditActive()) {
			return screen.bulkSelectionAllType(Waypoint.Type.CLUMP)
				&& screen.currentBulkEditSelection().stream().allMatch(waypoint -> waypoint != null && WaypointsClient.waypointManager.isClumpOpen(waypoint.getId()));
		}
		return screen.selected != null
			&& screen.selected.getType() == Waypoint.Type.CLUMP
			&& WaypointsClient.waypointManager.isClumpOpen(screen.selected.getId());
	}

	static void toggleOpenClump(WaypointListScreen screen) {
		if (screen.isBulkEditActive()) {
			if (!screen.bulkSelectionAllType(Waypoint.Type.CLUMP)) {
				return;
			}
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			boolean open = screen.currentBulkEditSelection().stream().allMatch(waypoint -> WaypointsClient.waypointManager.isClumpOpen(waypoint.getId()));
			screen.pushUndoState();
			for (Waypoint waypoint : screen.currentBulkEditSelection()) {
				if (waypoint != null) {
					WaypointsClient.waypointManager.setClumpOpen(waypoint.getId(), !open);
				}
			}
			WaypointsClient.saveWaypoints();
			screen.openClumpToggleButton.setMessage(openClumpLabel(screen));
			screen.updateActionButtons();
			return;
		}
		if (screen.selected == null || screen.selected.getType() != Waypoint.Type.CLUMP) {
			return;
		}
		if (screen.isSelectedLockedIncludingContainers()) {
			screen.updateActionButtons();
			return;
		}
		boolean open = WaypointsClient.waypointManager.isClumpOpen(screen.selected.getId());
		screen.pushUndoState();
		WaypointsClient.waypointManager.setClumpOpen(screen.selected.getId(), !open);
		WaypointsClient.saveWaypoints();
		screen.openClumpToggleButton.setMessage(openClumpLabel(screen));
		screen.updateActionButtons();
	}

	static boolean selectedSupportsDeleteOnArrival(WaypointListScreen screen) {
		return WaypointDeleteOnArrivalModel.supports(screen.selected);
	}

	static boolean effectiveDeleteOnArrivalForSelected(WaypointListScreen screen) {
		return WaypointDeleteOnArrivalModel.effectiveForSelection(screen.isBulkEditActive(), screen.currentBulkEditSelection(), screen.selected, WaypointsClient.getConfig());
	}

	static Component deleteOnArrivalLabel(WaypointListScreen screen) {
		return WaypointListDisplayText.onOffLabel("Delete on arrival", effectiveDeleteOnArrivalForSelected(screen));
	}

	static void toggleDeleteOnArrival(WaypointListScreen screen) {
		if (screen.isBulkEditActive()) {
			List<Waypoint> selection = screen.currentBulkEditSelection();
			if (selection.isEmpty() || !selection.stream().allMatch(WaypointListSpecialPropertyActions::supportsDeleteOnArrival)) {
				return;
			}
			if (screen.isCurrentEditLocked()) {
				return;
			}
			boolean next = !effectiveDeleteOnArrivalForSelected(screen);
			screen.pushUndoState();
			for (Waypoint waypoint : selection) {
				if (waypoint == null) {
					continue;
				}
				WaypointDeleteOnArrivalModel.setOverride(waypoint, next);
			}
			WaypointsClient.saveWaypoints();
			screen.deleteOnArrivalToggleButton.setMessage(deleteOnArrivalLabel(screen));
			screen.updateActionButtons();
			return;
		}
		if (!selectedSupportsDeleteOnArrival(screen) || screen.selected == null) {
			return;
		}
		if (screen.isSelectedLockedIncludingContainers()) {
			return;
		}
		boolean next = !effectiveDeleteOnArrivalForSelected(screen);
		screen.pushUndoState();
		WaypointDeleteOnArrivalModel.setOverride(screen.selected, next);
		WaypointsClient.saveWaypoints();
		screen.deleteOnArrivalToggleButton.setMessage(deleteOnArrivalLabel(screen));
		screen.updateActionButtons();
	}

	private static boolean supportsDeleteOnArrival(Waypoint waypoint) {
		return WaypointDeleteOnArrivalModel.supports(waypoint);
	}

	static Component groupCollapseDistanceLabel(WaypointListScreen screen, float value) {
		float global = WaypointsClient.getConfig().groupCollapseDistance;
		Waypoint anchor = screen.currentEditAnchor();
		boolean overridden = anchor != null && anchor.getType() == Waypoint.Type.GROUP && anchor.hasGroupCollapseDistanceOverride();
		return WaypointListDisplayText.groupCollapseDistanceLabel(global, value, overridden);
	}

	static float getSelectedGroupCollapseDistance(WaypointListScreen screen) {
		float global = WaypointsClient.getConfig().groupCollapseDistance;
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor == null || anchor.getType() != Waypoint.Type.GROUP) {
			return global;
		}
		return anchor.hasGroupCollapseDistanceOverride() ? anchor.getGroupCollapseDistanceOverride() : global;
	}

	static void setSelectedGroupCollapseDistance(WaypointListScreen screen, float value) {
		if (screen.isBulkEditActive()) {
			if (screen.currentBulkEditCollection() != EditCollection.GROUPS) {
				return;
			}
			if (screen.isCurrentEditLocked()) {
				screen.updateActionButtons();
				return;
			}
			float global = WaypointsClient.getConfig().groupCollapseDistance;
			float v = (Float.isFinite(value)) ? Math.max(0.0f, Math.min(128.0f, value)) : global;
			screen.pushUndoStateForEditIfNeeded("group-collapse");
			for (Waypoint waypoint : screen.currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (Math.abs(v - global) < 0.0001f) {
					waypoint.clearGroupCollapseDistanceOverride();
				} else {
					waypoint.setGroupCollapseDistanceOverride(v);
				}
			}
			WaypointsClient.saveWaypoints();
			screen.updateActionButtons();
			return;
		}
		if (screen.selected == null || screen.selected.getType() != Waypoint.Type.GROUP) {
			return;
		}
		if (screen.isSelectedLockedIncludingContainers()) {
			screen.updateActionButtons();
			return;
		}
		float global = WaypointsClient.getConfig().groupCollapseDistance;
		float v = (Float.isFinite(value)) ? Math.max(0.0f, Math.min(128.0f, value)) : global;
		screen.pushUndoStateForEditIfNeeded("group-collapse");
		if (Math.abs(v - global) < 0.0001f) {
			screen.selected.clearGroupCollapseDistanceOverride();
		} else {
			screen.selected.setGroupCollapseDistanceOverride(v);
		}
		WaypointsClient.saveWaypoints();
		screen.updateActionButtons();
	}
}







