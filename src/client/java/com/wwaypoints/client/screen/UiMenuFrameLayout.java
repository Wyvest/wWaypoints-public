package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Shared scale and outer frame for the waypoint menu and main settings window. */
final class UiMenuFrameLayout {
	private UiMenuFrameLayout() {}

	static float scale(Minecraft mc, ModConfig cfg, int actualW, int actualH) {
		float baseScale = UiScale.menuScaleFactor(mc, cfg);
		if (actualW <= 0 || actualH <= 0 || mc == null || mc.getWindow() == null) {
			return baseScale;
		}

		float desiredGuiScale = Mth.clamp(UiScale.menuTargetGuiScale(mc, cfg), 0.25f, 5.0f);

		float comfortableFit = Math.min(actualW / 980.0f, actualH / 620.0f);
		float minimumLayoutFit = desiredGuiScale >= 3.0f
			? Math.min(actualW / 640.0f, actualH / 360.0f)
			: Math.min(actualW / 760.0f, actualH / 420.0f);
		float fitScale = comfortableFit;
		if (desiredGuiScale > 2.0f) {
			float t = desiredGuiScale >= 3.0f ? 1.0f : Mth.clamp(desiredGuiScale - 2.0f, 0.0f, 1.0f);
			fitScale = Mth.lerp(t, comfortableFit, Math.max(comfortableFit, minimumLayoutFit));
		}

		float allowedMax = Math.min(baseScale, fitScale);
		float scale = Mth.clamp(allowedMax, 0.25f, baseScale);
		return UiScale.snapMenuScaleFactor(mc, scale, allowedMax);
	}

	static Bounds bounds(int width, int height, boolean largeUiScale) {
		int minDim = Math.min(width, height);
		int windowMargin = Math.max(8, Math.min(24, minDim / 18));
		int windowWidth = Math.min(width - windowMargin * 2, 920);
		int windowHeight = Math.min(height - windowMargin * 2, 560);
		boolean largeCompact = largeUiScale && (windowWidth < 760 || windowHeight < 430);
		if (largeCompact) {
			windowMargin = Math.max(6, Math.min(10, minDim / 36));
			windowWidth = Math.min(width - windowMargin * 2, 920);
			windowHeight = Math.min(height - windowMargin * 2, 560);
		}
		return new Bounds((width - windowWidth) / 2, (height - windowHeight) / 2, windowWidth, windowHeight, largeCompact);

	}

	record Bounds(int left, int top, int width, int height, boolean largeCompact) {}
}
