package com.wwaypoints.client;

final class WaypointSettingsResolver {
	private WaypointSettingsResolver() {
	}

	static ResolvedWaypointSettings resolve(Waypoint waypoint, ModConfig defaults) {
		boolean renderThroughWalls = defaults.renderThroughWalls;
		int outlineOpacity = defaults.outlineOpacityPercent;
		int fillOpacity = defaults.fillOpacityPercent;
		float outlineThickness = defaults.outlineThickness;
		float iconScale = defaults.iconScale;
		boolean showDistance = defaults.showDistance;
		if (waypoint != null) {
			if (waypoint.hasRenderThroughWallsOverride()) {
				renderThroughWalls = Boolean.TRUE.equals(waypoint.getRenderThroughWallsOverride());
			}
			if (waypoint.hasOutlineOpacityPercentOverride()) {
				outlineOpacity = waypoint.getOutlineOpacityPercentOverride();
			}
			if (waypoint.hasFillOpacityPercentOverride()) {
				fillOpacity = waypoint.getFillOpacityPercentOverride();
			}
			if (waypoint.hasOutlineThicknessOverride()) {
				outlineThickness = waypoint.getOutlineThicknessOverride();
			}
			if (waypoint.hasIconScaleOverride()) {
				iconScale = waypoint.getIconScaleOverride();
			}
			if (waypoint.hasShowDistanceOverride()) {
				showDistance = Boolean.TRUE.equals(waypoint.getShowDistanceOverride());
			}
		}
		return new ResolvedWaypointSettings(
			renderThroughWalls,
			outlineOpacity,
			fillOpacity,
			outlineThickness,
			iconScale,
			showDistance
		);
	}
}
