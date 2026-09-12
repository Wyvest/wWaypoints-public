package com.wwaypoints.protocol;

/** Stable feature bits used by the {@code wwaypoints:policy} protocol. */
public enum WaypointsFeature {
	ENTIRE_MOD(0),
	SNEAK_MODIFICATIONS(1),
	// Bits 2-4 are retired; never reinterpret old server masks as sign policy.
	SIGN_MODIFICATIONS(5);

	private final int mask;

	WaypointsFeature(int bit) {
		this.mask = 1 << bit;
	}

	public int mask() {
		return mask;
	}
}
