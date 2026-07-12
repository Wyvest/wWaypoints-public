package com.wwaypoints.render;

final class FirstLetterIconMath {
	private static final float MIN_FIT_SCALE = 0.1F;
	private static final float MAX_FIT_SCALE = 2.5F;

	private FirstLetterIconMath() {
	}

	static float fitScale(float targetPixels, int inkWidth, int inkHeight, int fontLineHeight) {
		float target = Float.isFinite(targetPixels) ? Math.max(1.0F, targetPixels) : 16.0F;
		float measuredFit = Math.min(target / Math.max(1, inkWidth), target / Math.max(1, inkHeight));
		// Font reloads can transiently expose a one-pixel glyph bound. The line height
		// remains stable, so it provides a safe lower bound for a normal initial.
		int stableHeightFloor = Math.max(1, fontLineHeight - 2);
		float stableFontLimit = target / stableHeightFloor;
		float safeMaximum = Math.max(MIN_FIT_SCALE, Math.min(MAX_FIT_SCALE, stableFontLimit));
		return Math.max(MIN_FIT_SCALE, Math.min(measuredFit, safeMaximum));
	}
}
