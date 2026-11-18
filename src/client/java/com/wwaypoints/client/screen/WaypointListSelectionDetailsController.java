package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;

final class WaypointListSelectionDetailsController {
	private WaypointListSelectionDetailsController() {
	}

	static void selectWaypoint(WaypointListScreen screen, Waypoint waypoint) {
		if (waypoint == null) {
			screen.enterCreateMode(false);
			screen.rebuildList();
			return;
		}
		WaypointListSelectionController.setPassiveSelectedId(screen, null);
		screen.selected = waypoint;
		screen.selectedSnapshot = SelectedSnapshot.from(waypoint);
		screen.dirty = false;
		screen.editUndoCaptured = false;

		screen.clearCreateCoordHints();

		screen.suppressFieldUpdates = true;
		String waypointName = waypoint.getName() == null ? "" : waypoint.getName();
		screen.nameField.setMaxLength(WaypointListRules.nameFieldMaxLength(waypointName));
		screen.nameField.setValue(waypointName);

		if (waypoint.getType() == Waypoint.Type.GROUP) {
			double[] avg = WaypointListFormat.groupAverage(waypoint.getId(), WaypointsClient.waypointManager);
			if (avg != null) {
				screen.xField.setValue(Integer.toString((int) Math.round(avg[0])));
				screen.yField.setValue(Integer.toString((int) Math.round(avg[1])));
				screen.zField.setValue(Integer.toString((int) Math.round(avg[2])));
			} else {
				screen.xField.setValue(Integer.toString(waypoint.getX()));
				screen.yField.setValue(Integer.toString(waypoint.getY()));
				screen.zField.setValue(Integer.toString(waypoint.getZ()));
			}
		} else if (waypoint.getType() == Waypoint.Type.CLUMP) {
			double[] avg = WaypointsClient.waypointManager.clumpAverage(waypoint.getId());
			if (avg != null) {
				screen.xField.setValue(Integer.toString((int) Math.round(avg[0])));
				screen.yField.setValue(Integer.toString((int) Math.round(avg[1])));
				screen.zField.setValue(Integer.toString((int) Math.round(avg[2])));
			} else {
				screen.xField.setValue(Integer.toString(waypoint.getX()));
				screen.yField.setValue(Integer.toString(waypoint.getY()));
				screen.zField.setValue(Integer.toString(waypoint.getZ()));
			}
		} else {
			screen.xField.setValue(Integer.toString(waypoint.getX()));
			screen.yField.setValue(waypoint.isDynamicY() ? waypoint.getDynamicYLabel() : Integer.toString(waypoint.getY()));
			screen.zField.setValue(Integer.toString(waypoint.getZ()));
		}
		screen.suppressFieldUpdates = false;

		WaypointListColorPickerController.setCurrentHsv(screen, waypoint.getHueDeg(), waypoint.getSaturation(), waypoint.getValue(), false);

		screen.updateActionButtons();
		screen.rebuildList();
	}
}







