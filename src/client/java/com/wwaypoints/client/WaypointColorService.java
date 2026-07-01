package com.wwaypoints.client;

public final class WaypointColorService {
	private WaypointColorService() {
	}

	public static int pickNewWaypointColor(ModConfig config, Waypoint.Type type) {
		return WaypointColors.cycle(false).rgb();
	}
}
