package com.wwaypoints.api;

import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import java.util.List;

/**
 * Lets another client mod draw the player's waypoints in its own HUD, for example on a compass.
 *
 * <p>The list follows the labels wWaypoints draws, so hidden waypoints and folders, the hide distance, collapsed
 * groups, distance fades and server restrictions already apply. Rules for a single part of a label, such as hiding its
 * icon when near, do not. Waypoints outside the player's view are included.
 */
public final class VisibleWaypoints {
	private VisibleWaypoints() {
	}

	/**
	 * Returns the waypoints from the last drawn HUD frame, nearest first, refreshed once per client tick. The list is
	 * empty outside a world, until the first frame in a new world or dimension, and while a server switches wWaypoints
	 * off. It is immutable. Call this from the render thread.
	 */
	public static List<VisibleWaypoint> get() {
		return WaypointOverlayLabelRenderer.visibleWaypoints();
	}
}
