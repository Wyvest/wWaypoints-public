package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;

final class WaypointTypeDefaultsUtil {
	private WaypointTypeDefaultsUtil() {
	}

	static Waypoint.Type normalizeType(Waypoint.Type type) {
		return type != null ? type : Waypoint.Type.NORMAL;
	}

	static ModConfig.TypeDefaults copyDefaults(ModConfig.TypeDefaults src) {
		return src != null ? src.copy() : new ModConfig.TypeDefaults();
	}
}
