package com.wwaypoints.client.screen;

/** Slow illustrative energy transfer, not a progress indicator or entitlement state. */
record PartyPowerPulse(float position, float strength, float arrival) {
	static final long PERIOD_MILLIS = 4000L;

	float actionIntensity(boolean highlighted) {
		return highlighted ? 1.0F : 0.2F + arrival * 0.45F;
	}

	static PartyPowerPulse sample(long timeMillis, boolean animated) {
		if (!animated) return new PartyPowerPulse(0.5F, 0.0F, 0.35F);
		float phase = Math.floorMod(timeMillis, PERIOD_MILLIS) / (float) PERIOD_MILLIS;
		float position = Math.min(1.0F, phase / 0.65F);
		float strength = phase < 0.65F ? (float) Math.sin(position * Math.PI) : 0.0F;
		float arrival = phase >= 0.45F && phase < 0.95F
			? (float) Math.sin((phase - 0.45F) / 0.5F * Math.PI) : 0.0F;
		return new PartyPowerPulse(position, strength, arrival);
	}
}
