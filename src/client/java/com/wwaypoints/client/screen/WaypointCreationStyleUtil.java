package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointCreationStyle;

import com.wwaypoints.client.Waypoint;

final class WaypointCreationStyleUtil {
	private WaypointCreationStyleUtil() {
	}

	static Waypoint.Type normalizeType(Waypoint.Type type) {
		return type != null ? type : Waypoint.Type.NORMAL;
	}

	static WaypointCreationStyle copyStyle(WaypointCreationStyle src) {
		return src != null ? src.copy() : new WaypointCreationStyle();
	}
}
