package com.wwaypoints.client;

import net.minecraft.util.Mth;

import java.util.Random;

public final class WaypointColorService {
	private static final int DEFAULT_NORMAL_COLOR = 0xFFFFFF;
	private static final float RANDOM_HUE_MIN_DELTA = 28.0f;
	private static final float RANDOM_HUE_MIN_DELTA_2 = 16.0f;
	private static final float RANDOM_HUE_JITTER = 8.0f;
	private static final float RANDOM_GREY_V_MIN = 0.15f;
	private static final float RANDOM_GREY_V_MAX = 0.80f;
	private static final float RANDOM_GREY_MIN_V_DELTA = 0.12f;
	private static final float RANDOM_GREY_JITTER = 0.04f;
	private static final float RANDOM_CLUMP_V_MIN_CLUMPS_ONLY = 0.55f;
	private static final float RANDOM_CLUMP_V_MAX_CLUMPS_ONLY = 0.92f;

	private static final Random RANDOM_COLOR_RNG = new Random();

	private static float lastHue = Float.NaN;
	private static float lastHue2 = Float.NaN;
	private static float lastGreyV = Float.NaN;

	private WaypointColorService() {
	}

	public static int pickNewWaypointColor(ModConfig config, Waypoint.Type type) {
		ModConfig.RandomColorsMode mode = config != null && config.randomColorsMode != null ? config.randomColorsMode : ModConfig.RandomColorsMode.ON;
		boolean isClump = type == Waypoint.Type.CLUMP;
		if (mode == ModConfig.RandomColorsMode.OFF) {
			if (!isClump) {
				return userDefaultSingleColor(config);
			}
			return pickOffModeClumpGrey();
		}
		if (mode == ModConfig.RandomColorsMode.CLUMPS_ONLY && !isClump) {
			return userDefaultSingleColor(config);
		}
		if (mode == ModConfig.RandomColorsMode.CLUMPS_ONLY && isClump) {
			return pickClumpsOnlyClumpColor();
		}
		return pickOnModeColor(isClump);
	}

	private static int userDefaultSingleColor(ModConfig config) {
		if (config == null) {
			return DEFAULT_NORMAL_COLOR;
		}
		int rgb = config.labelStylistPreviewColorRgb;
		return rgb >= 0 ? (rgb & 0xFFFFFF) : DEFAULT_NORMAL_COLOR;
	}

	private static int pickOffModeClumpGrey() {
		float v = pickGreyVUnbiased();
		return Mth.hsvToRgb(0.0f, 0.0f, v) & 0xFFFFFF;
	}

	private static float pickGreyVUnbiased() {
		float candidate = randomBetween(RANDOM_GREY_V_MIN, RANDOM_GREY_V_MAX);
		if (!Float.isNaN(lastGreyV) && Math.abs(candidate - lastGreyV) < RANDOM_GREY_MIN_V_DELTA) {
			float dir = RANDOM_COLOR_RNG.nextBoolean() ? 1.0f : -1.0f;
			candidate = lastGreyV + dir * RANDOM_GREY_MIN_V_DELTA + randomBetween(-RANDOM_GREY_JITTER, RANDOM_GREY_JITTER);
			candidate = Mth.clamp(candidate, RANDOM_GREY_V_MIN, RANDOM_GREY_V_MAX);
			if (Math.abs(candidate - lastGreyV) < RANDOM_GREY_MIN_V_DELTA) {
				candidate = Mth.clamp(lastGreyV - dir * RANDOM_GREY_MIN_V_DELTA, RANDOM_GREY_V_MIN, RANDOM_GREY_V_MAX);
			}
		}
		lastGreyV = candidate;
		return candidate;
	}

	private static int pickOnModeColor(boolean clump) {
		float hue = pickHueUnbiased();
		float saturation = clump ? randomBetween(0.80f, 1.00f) : randomBetween(0.45f, 0.65f);
		float value = clump ? randomBetween(0.80f, 0.95f) : randomBetween(0.90f, 1.00f);
		return Mth.hsvToRgb(hue / 360.0f, saturation, value) & 0xFFFFFF;
	}

	private static int pickClumpsOnlyClumpColor() {
		float hue = pickHueUnbiased();
		float saturation = randomBetween(0.80f, 1.00f);
		float value = randomBetween(RANDOM_CLUMP_V_MIN_CLUMPS_ONLY, RANDOM_CLUMP_V_MAX_CLUMPS_ONLY);
		return Mth.hsvToRgb(hue / 360.0f, saturation, value) & 0xFFFFFF;
	}

	private static float pickHueUnbiased() {
		float candidate = RANDOM_COLOR_RNG.nextFloat() * 360.0f;
		if (!Float.isNaN(lastHue)) {
			float d = angularDistanceDeg(candidate, lastHue);
			if (d < RANDOM_HUE_MIN_DELTA) {
				float dir = RANDOM_COLOR_RNG.nextBoolean() ? 1.0f : -1.0f;
				candidate = normalizeHueDeg(lastHue + dir * RANDOM_HUE_MIN_DELTA + randomBetween(-RANDOM_HUE_JITTER, RANDOM_HUE_JITTER));
			}
			if (!Float.isNaN(lastHue2)) {
				float d2 = angularDistanceDeg(candidate, lastHue2);
				if (d2 < RANDOM_HUE_MIN_DELTA_2) {
					float dir2 = RANDOM_COLOR_RNG.nextBoolean() ? 1.0f : -1.0f;
					candidate = normalizeHueDeg(candidate + dir2 * (RANDOM_HUE_MIN_DELTA_2 - d2) + randomBetween(-RANDOM_HUE_JITTER, RANDOM_HUE_JITTER));
				}
			}
			if (angularDistanceDeg(candidate, lastHue) < RANDOM_HUE_MIN_DELTA) {
				float dir = RANDOM_COLOR_RNG.nextBoolean() ? 1.0f : -1.0f;
				candidate = normalizeHueDeg(lastHue + dir * RANDOM_HUE_MIN_DELTA + randomBetween(-RANDOM_HUE_JITTER, RANDOM_HUE_JITTER));
			}
		}
		lastHue2 = lastHue;
		lastHue = candidate;
		return candidate;
	}

	private static float angularDistanceDeg(float a, float b) {
		float delta = Math.abs(a - b);
		return Math.min(delta, 360.0f - delta);
	}

	private static float normalizeHueDeg(float hue) {
		hue = hue % 360.0f;
		if (hue < 0.0f) {
			hue += 360.0f;
		}
		return hue;
	}

	private static float randomBetween(float min, float max) {
		if (max <= min) {
			return min;
		}
		return min + RANDOM_COLOR_RNG.nextFloat() * (max - min);
	}
}
