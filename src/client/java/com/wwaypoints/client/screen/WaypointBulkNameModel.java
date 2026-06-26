package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;

import java.util.List;

final class WaypointBulkNameModel {
	private WaypointBulkNameModel() {
	}

	static Result resolve(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) {
			return new Result("", false);
		}
		String common = null;
		boolean mixed = false;
		for (Waypoint waypoint : selection) {
			if (waypoint == null) {
				continue;
			}
			String name = waypoint.getName() != null ? waypoint.getName() : "";
			if (common == null) {
				common = name;
			} else if (!common.equals(name)) {
				mixed = true;
				break;
			}
		}
		return new Result(mixed ? "" : (common != null ? common : ""), mixed);
	}

	record Result(String value, boolean mixed) {
	}
}







