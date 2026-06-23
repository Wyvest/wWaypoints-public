package com.wwaypoints.client;

public final class ResolvedWaypointSettings {
	public final boolean renderThroughWalls;
	public final int outlineOpacityPercent;
	public final int fillOpacityPercent;
	public final float outlineThickness;
	public final float iconScale;
	public final boolean showDistance;

	ResolvedWaypointSettings(
		boolean renderThroughWalls,
		int outlineOpacityPercent,
		int fillOpacityPercent,
		float outlineThickness,
		float iconScale,
		boolean showDistance
	) {
		this.renderThroughWalls = renderThroughWalls;
		this.outlineOpacityPercent = outlineOpacityPercent;
		this.fillOpacityPercent = fillOpacityPercent;
		this.outlineThickness = outlineThickness;
		this.iconScale = iconScale;
		this.showDistance = showDistance;
	}
}
