package com.wwaypoints.protocol;

/** Stable feature bits used by the {@code wwaypoints:policy} protocol. */
public enum WaypointsFeature {
	ENTIRE_MOD(0),
	SNEAK_MODIFICATIONS(1),
	DEATH_WAYPOINTS(2),
	CHAT_COORDINATE_CAPTURE(3),
	HOPLITE_HELPERS(4);

	private final int mask;

	WaypointsFeature(int bit) {
		this.mask = 1 << bit;
	}

	public int mask() {
		return mask;
	}
}
