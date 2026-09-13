package com.wwaypoints.client.screen;

/** Deliberate buildup, a quicker release, and a separately timed confirmation. */
final class MembershipCelebrationTiming {
	static final double EFFECT_SECONDS = 3.6;
	static final double TOTAL_SECONDS = 7.4;
	private MembershipCelebrationTiming() { }
	static double effectTime(double seconds) {
		// Preserve each effect's choreography, giving its first half 2.4 seconds to develop.
		double elapsed = Math.max(0, seconds);
		return elapsed <= 2.4 ? elapsed * (1.6 / 2.4)
			: Math.min(MembershipCelebrationClock.DURATION, 1.6 + (elapsed - 2.4) * (1.6 / 1.2));
	}
	static double dock(double seconds) { return MembershipCelebrationRenderer.ease((seconds - 2.65) / 0.95); }
	static double exit(double seconds) { return MembershipCelebrationRenderer.ease((seconds - 6.7) / 0.7); }
	static double messageAlpha(double seconds) {
		return MembershipCelebrationRenderer.ease((seconds - 2.1) / 0.5) * (1 - exit(seconds));
	}
	static double dim(double seconds) { return 0.3 * (1 - dock(seconds)); }
}
