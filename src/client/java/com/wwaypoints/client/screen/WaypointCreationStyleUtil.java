package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointCreationStyle;

final class WaypointCreationStyleUtil {
	private WaypointCreationStyleUtil() {
	}

	static WaypointCreationStyle copyStyle(WaypointCreationStyle src) {
		return src != null ? src.copy() : new WaypointCreationStyle();
	}
}
