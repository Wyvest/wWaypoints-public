package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class UiScale {
	private UiScale() {}

	public static final float MENU_SCALE_SMALL = 1.0f;
	public static final float MENU_SCALE_MEDIUM = 2.0f;
	public static final float MENU_SCALE_LARGE = 3.0f;

	private static final float REFERENCE_SCREEN_HEIGHT = 1440.0f;
	private static final float HIGH_RES_LARGE_REFERENCE = 4.0f;
	private static final float LOW_RES_SMALL_REFERENCE = 0.75f;
	private static final float MID_RES_MEDIUM_REFERENCE = 2.5f;
	private static final int LOW_RES_SCREEN_HEIGHT = 900;
	private static final int MID_RES_SCREEN_HEIGHT = 1300;

	/**
	 * Scale factor for waypoint menus. The configured preset is adjusted by display
	 * height and snapped to a whole effective pixel scale so text stays crisp.
	 */
	public static float menuScaleFactor(Minecraft mc, ModConfig cfg) {
		if (cfg == null) {
			return 1.0f;
		}
		if (mc == null || mc.getWindow() == null) {
			return 1.0f;
		}
		double actual = mc.getWindow().getGuiScale();
		if (!(actual > 0.0)) {
			return 1.0f;
		}
		float factor = (float) (menuTargetGuiScale(mc, cfg) / actual);
		// Clamp to keep screens usable even with extreme GUI scale mismatches.
		float clamped = Mth.clamp(factor, 0.25f, 5.00f);
		return snapMenuScaleFactor(mc, clamped, clamped);
	}

	public static float menuTargetGuiScale(Minecraft mc, ModConfig cfg) {
		if (cfg == null || mc == null || mc.getWindow() == null) {
			return MENU_SCALE_MEDIUM;
		}
		int screenHeight = mc.getWindow().getScreenHeight();
		return menuTargetGuiScaleForScreenHeight(screenHeight, cfg.waypointMenuGuiScale);
	}

	public static float menuTargetGuiScaleForScreenHeight(int screenHeight, float configuredScale) {
		float referenceScale = adaptiveMenuReferenceScale(screenHeight, configuredScale);
		float heightRatio = screenHeight > 0 ? screenHeight / REFERENCE_SCREEN_HEIGHT : 1.0f;
		float scaled = referenceScale * heightRatio;
		float targetScale = Math.round(scaled);
		if (referenceScale == MENU_SCALE_MEDIUM) {
			targetScale = Math.max(MENU_SCALE_MEDIUM, targetScale);
		} else if (referenceScale == MID_RES_MEDIUM_REFERENCE) {
			targetScale = Math.max(MID_RES_MEDIUM_REFERENCE, scaled);
		} else if (referenceScale == MENU_SCALE_LARGE) {
			float largeScaled = HIGH_RES_LARGE_REFERENCE * heightRatio;
			targetScale = Math.max(MENU_SCALE_LARGE, (int) Math.ceil(largeScaled - 0.0001f));
		}
		// Minecraft's bitmap font becomes illegible below one physical pixel per
		// font pixel. Keep the adaptive Small preset native-sized at minimum.
		return Mth.clamp(targetScale, 1.0f, 5.0f);
	}

	public static float normalizeMenuReferenceScale(float value) {
		if (!Float.isFinite(value)) {
			return MENU_SCALE_MEDIUM;
		}
		if (value <= 1.5f) {
			return MENU_SCALE_SMALL;
		}
		if (value < 2.25f) {
			return MENU_SCALE_MEDIUM;
		}
		if (value < 2.75f) {
			return MENU_SCALE_MEDIUM;
		}
		return MENU_SCALE_LARGE;
	}

	public static float adaptiveMenuReferenceScale(int screenHeight, float configuredScale) {
		float normalized = normalizeMenuReferenceScale(configuredScale);
		if (normalized == MENU_SCALE_SMALL && screenHeight > 0 && screenHeight <= LOW_RES_SCREEN_HEIGHT) {
			return LOW_RES_SMALL_REFERENCE;
		}
		if (normalized == MENU_SCALE_MEDIUM && screenHeight > 0 && screenHeight < MID_RES_SCREEN_HEIGHT) {
			return MID_RES_MEDIUM_REFERENCE;
		}
		return normalized;
	}

	public static boolean usesLargeMenuLayout(Minecraft mc, ModConfig cfg) {
		if (cfg == null) {
			return false;
		}
		int screenHeight = mc != null && mc.getWindow() != null ? mc.getWindow().getScreenHeight() : 0;
		return adaptiveMenuReferenceScale(screenHeight, cfg.waypointMenuGuiScale) >= MID_RES_MEDIUM_REFERENCE;
	}

	public static String menuReferenceScaleLabel(Float value) {
		float normalized = normalizeMenuReferenceScale(value != null ? value : MENU_SCALE_MEDIUM);
		if (normalized == MENU_SCALE_SMALL) {
			return "Small";
		}
		if (normalized == MENU_SCALE_LARGE) {
			return "Large";
		}
		return "Medium";
	}

	public static float snapMenuScaleFactor(Minecraft mc, float scale, float maxScale) {
		if (mc == null || mc.getWindow() == null) {
			return scale;
		}
		double actual = mc.getWindow().getGuiScale();
		if (!(actual > 0.0)) {
			return scale;
		}
		float allowedMax = Math.max(0.25f, maxScale);
		int nearestEffectiveScale = Math.max(1, Math.round(scale * (float) actual));
		int maxEffectiveScale = Math.max(1, (int) Math.floor(allowedMax * (float) actual + 0.001f));
		int effectiveScale = Math.min(nearestEffectiveScale, maxEffectiveScale);
		// When the frame cannot fit at a full pixel, shrink its layout and
		// let its contents scroll. Fractional pixels drop strokes from the bitmap font.
		return (float) (effectiveScale / actual);
	}

	public static int s(int base, float factor, int min) {
		return Math.max(min, Math.round(base * factor));
	}

	public static int s(int base, float factor) {
		return s(base, factor, 1);
	}

	public static float sf(float base, float factor) {
		return base * factor;
	}
}
