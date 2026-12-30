package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;

/**
 * Tells the coordinates a player typed apart from those only filled in from the waypoint. Another
 * player can move a shared waypoint while its details are open, so an axis nobody typed in follows
 * the waypoint instead of writing its old text back.
 */
final class WaypointCoordinateEdits {
	record Text(String x, String y, String z) {
		static Text of(Waypoint waypoint) {
			return new Text(Integer.toString(waypoint.getX()),
				waypoint.isDynamicY() ? waypoint.getDynamicYLabel() : Integer.toString(waypoint.getY()),
				Integer.toString(waypoint.getZ()));
		}
	}

	private Text seen = new Text("", "", "");
	private boolean xTyped, yTyped, zTyped;

	/** The fields were just filled in from a waypoint. */
	void filled(Text text) {
		seen = text;
		xTyped = yTyped = zTyped = false;
	}

	/** The text to apply. An axis stays typed until the next fill, even if its old text is typed again. */
	Text resolve(Text shown, Waypoint waypoint) {
		xTyped |= !shown.x().equals(seen.x());
		yTyped |= !shown.y().equals(seen.y());
		zTyped |= !shown.z().equals(seen.z());
		Text current = Text.of(waypoint);
		seen = new Text(xTyped ? shown.x() : current.x(), yTyped ? shown.y() : current.y(), zTyped ? shown.z() : current.z());
		return seen;
	}
}
