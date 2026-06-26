package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import java.util.List;

final class WaypointDeleteOnArrivalModel {
	private WaypointDeleteOnArrivalModel() {
	}

	static boolean supports(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return false;
		}
		return waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || WaypointsClient.isAutoPickWaypoint(waypoint) || waypoint.isAutoPickWaypoint();
	}

	static boolean effective(Waypoint waypoint, ModConfig config) {
		if (!supports(waypoint) || waypoint == null) {
			return true;
		}
		if (waypoint.isDeathWaypoint()) {
			return waypoint.isDeleteOnArrival();
		}
		if (waypoint.hasDeleteOnArrivalOverride()) {
			return waypoint.isDeleteOnArrival();
		}
		if (config == null) {
			return true;
		}
		if (waypoint.isAutoSupplyDrop()) {
			return config.hopliteSupplyDropDeleteOnArrivalDefault == null || config.hopliteSupplyDropDeleteOnArrivalDefault;
		}
		return config.hopliteAutoPickDeleteOnArrivalDefault == null || config.hopliteAutoPickDeleteOnArrivalDefault;
	}

	static boolean effectiveForSelection(boolean bulkEditActive, List<Waypoint> selection, Waypoint selected, ModConfig config) {
		if (bulkEditActive) {
			if (selection == null || selection.isEmpty() || !selection.stream().allMatch(WaypointDeleteOnArrivalModel::supports)) {
				return true;
			}
			return selection.stream().allMatch(waypoint -> effective(waypoint, config));
		}
		return effective(selected, config);
	}

	static void setOverride(Waypoint waypoint, boolean enabled) {
		if (waypoint == null) {
			return;
		}
		waypoint.setDeleteOnArrivalOverride(enabled);
		if (!waypoint.isAutoPickWaypoint() && WaypointsClient.isAutoPickWaypoint(waypoint)) {
			waypoint.setAutoPickWaypoint(true);
		}
	}
}







