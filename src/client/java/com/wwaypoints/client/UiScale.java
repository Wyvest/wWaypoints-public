package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class UiScale {
	private UiScale() {}

	private static final float REFERENCE_SCREEN_HEIGHT = 1440.0f;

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
		return Mth.clamp(factor, 0.25f, 5.00f);
	}

	public static float menuTargetGuiScale(Minecraft mc, ModConfig cfg) {
		if (cfg == null || mc == null || mc.getWindow() == null) {
			return 2.0f;
		}
		int referenceScale = Math.round(cfg.waypointMenuGuiScale);
		if (referenceScale < 1 || referenceScale > 3) {
			referenceScale = Mth.clamp(referenceScale, 1, 3);
		}
		int screenHeight = mc.getWindow().getScreenHeight();
		float heightRatio = screenHeight > 0 ? screenHeight / REFERENCE_SCREEN_HEIGHT : 1.0f;
		float scaled = referenceScale * heightRatio;
		int targetScale = Math.round(scaled);
		if (referenceScale == 2) {
			targetScale = Math.max(2, targetScale);
		} else if (referenceScale == 3) {
			targetScale = Math.max(3, (int) Math.ceil(scaled - 0.0001f));
		}
		return Mth.clamp(targetScale, 1, 5);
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
		return Mth.clamp((float) (effectiveScale / actual), 0.25f, allowedMax);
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
