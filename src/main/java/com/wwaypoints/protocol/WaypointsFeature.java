package com.wwaypoints.protocol;

/** Stable feature bits used by the {@code wwaypoints:policy} protocol. */
public enum WaypointsFeature {
	ENTIRE_MOD(0),
	SNEAK_MODIFICATIONS(1),
	SIGN_MODIFICATIONS(2);

	private final int mask;

	WaypointsFeature(int bit) {
		this.mask = 1 << bit;
	}

	public int mask() {
		return mask;
	}
}
