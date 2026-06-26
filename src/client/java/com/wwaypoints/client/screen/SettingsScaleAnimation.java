package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;

final class SettingsScaleAnimation {
	private SettingsScaleAnimation() {
	}

	static void applyUiScaleChangeAnimated(SettingsScreen screen, ModConfig cfg, int selectedScale) {
		if (cfg == null) {
			return;
		}
		int targetScale = Mth.clamp(selectedScale, 1, 3);
		Rect target = computeTargetRect(screen, cfg, targetScale);
		beginToRect(screen, target.left(), target.top(), target.right(), target.bottom(), () -> {
			cfg.ignoreMinecraftGuiScale = true;
			cfg.waypointMenuGuiScale = targetScale;
			WaypointsClient.saveConfig();
		});
	}

	static boolean finishPendingIfDone(SettingsScreen screen) {
		if (screen.pendingUiScaleChange == null) {
			return false;
		}
		long elapsed = System.currentTimeMillis() - screen.scaleAnimStartMs;
		if (screen.scaleAnimActive && elapsed < SettingsScreen.SCALE_ANIM_DURATION_MS) {
			return false;
		}
		Runnable change = screen.pendingUiScaleChange;
		float finalScaleX = screen.scaleAnimToScaleX;
		float finalScaleY = screen.scaleAnimToScaleY;
		float finalTranslateX = screen.scaleAnimToTranslateX;
		float finalTranslateY = screen.scaleAnimToTranslateY;
		screen.pendingUiScaleChange = null;
		screen.scaleAnimActive = false;
		screen.scaleAnimStartMs = 0L;
		screen.scaleAnimFromScaleX = screen.screenScale;
		screen.scaleAnimFromScaleY = screen.screenScale;
		screen.scaleAnimFromTranslateX = 0.0F;
		screen.scaleAnimFromTranslateY = 0.0F;
		screen.scaleAnimToScaleX = screen.screenScale;
		screen.scaleAnimToScaleY = screen.screenScale;
		screen.scaleAnimToTranslateX = 0.0F;
		screen.scaleAnimToTranslateY = 0.0F;
		change.run();
		screen.scaleVisualOverrideActive = true;
		screen.scaleVisualOverrideScaleX = finalScaleX;
		screen.scaleVisualOverrideScaleY = finalScaleY;
		screen.scaleVisualOverrideTranslateX = finalTranslateX;
		screen.scaleVisualOverrideTranslateY = finalTranslateY;
		return true;
	}

	static float renderScaleX(SettingsScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return screen.scaleVisualOverrideActive ? screen.scaleVisualOverrideScaleX : screen.screenScale;
		}
		return Mth.lerp(ease(screen), screen.scaleAnimFromScaleX, screen.scaleAnimToScaleX);
	}

	static float renderScaleY(SettingsScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return screen.scaleVisualOverrideActive ? screen.scaleVisualOverrideScaleY : screen.screenScale;
		}
		return Mth.lerp(ease(screen), screen.scaleAnimFromScaleY, screen.scaleAnimToScaleY);
	}

	static float translateX(SettingsScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return screen.scaleVisualOverrideActive ? screen.scaleVisualOverrideTranslateX : 0.0F;
		}
		return Mth.lerp(ease(screen), screen.scaleAnimFromTranslateX, screen.scaleAnimToTranslateX);
	}

	static float translateY(SettingsScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return screen.scaleVisualOverrideActive ? screen.scaleVisualOverrideTranslateY : 0.0F;
		}
		return Mth.lerp(ease(screen), screen.scaleAnimFromTranslateY, screen.scaleAnimToTranslateY);
	}

	static int actualGuiWidth(SettingsScreen screen) {
		Minecraft mc = screen.minecraftClient() != null ? screen.minecraftClient() : Minecraft.getInstance();
		return mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : Math.max(1, Math.round(screen.width * screen.screenScale));
	}

	static int actualGuiHeight(SettingsScreen screen) {
		Minecraft mc = screen.minecraftClient() != null ? screen.minecraftClient() : Minecraft.getInstance();
		return mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : Math.max(1, Math.round(screen.height * screen.screenScale));
	}

	static MouseButtonEvent scaleMouseEvent(SettingsScreen screen, MouseButtonEvent event) {
		float tx = translateX(screen);
		float ty = translateY(screen);
		return new MouseButtonEvent((event.x() - tx) / renderScaleX(screen), (event.y() - ty) / renderScaleY(screen), event.buttonInfo());
	}

	static double scaledMouseX(SettingsScreen screen, double mouseX) {
		return (mouseX - translateX(screen)) / renderScaleX(screen);
	}

	static double scaledMouseY(SettingsScreen screen, double mouseY) {
		return (mouseY - translateY(screen)) / renderScaleY(screen);
	}

	private static Rect computeTargetRect(SettingsScreen screen, ModConfig cfg, int targetScale) {
		float prevScale = cfg.waypointMenuGuiScale;
		boolean prevIgnore = cfg.ignoreMinecraftGuiScale;
		try {
			cfg.ignoreMinecraftGuiScale = true;
			cfg.waypointMenuGuiScale = targetScale;
			Minecraft mc = screen.minecraftClient() != null ? screen.minecraftClient() : Minecraft.getInstance();
			float targetScreenScale = computeScreenScaleForCurrentConfig(mc);
			int targetWidth = Math.max(1, Math.round(mc.getWindow().getGuiScaledWidth() / targetScreenScale));
			int targetHeight = Math.max(1, Math.round(mc.getWindow().getGuiScaledHeight() / targetScreenScale));
			SettingsFrameLayout.Frame frame = SettingsFrameLayout.frame(SettingsScreen.windowedMode, targetWidth, targetHeight, 8);
			return new Rect(
				frame.frameLeft() * targetScreenScale,
				frame.frameTop() * targetScreenScale,
				frame.frameRight() * targetScreenScale,
				frame.frameBottom() * targetScreenScale
			);
		} finally {
			cfg.waypointMenuGuiScale = prevScale;
			cfg.ignoreMinecraftGuiScale = prevIgnore;
		}
	}

	private static float computeScreenScaleForCurrentConfig(Minecraft mc) {
		float baseScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		float desiredGuiScale = Mth.clamp(UiScale.menuTargetGuiScale(mc, WaypointsClient.getConfig()), 1.0F, 5.0F);
		final float targetW = desiredGuiScale >= 3.0F ? 640.0F : 980.0F;
		final float targetH = desiredGuiScale >= 3.0F ? 360.0F : 560.0F;
		float fitScale = Math.min(1.0F, Math.min(actualW / targetW, actualH / targetH));
		float scale = Mth.clamp(Math.min(baseScale, fitScale), 0.25F, baseScale);
		double actualGuiScale = mc.getWindow().getGuiScale();
		if (actualGuiScale > 0.0) {
			int effectivePx = Math.max(1, Math.round(scale * (float) actualGuiScale));
			scale = Mth.clamp((float) (effectivePx / actualGuiScale), 0.25F, baseScale);
		}
		return scale;
	}

	private static void beginToRect(SettingsScreen screen, float targetLeft, float targetTop, float targetRight, float targetBottom, Runnable finalChange) {
		float fromScaleX = renderScaleX(screen);
		float fromScaleY = renderScaleY(screen);
		float fromTranslateX = translateX(screen);
		float fromTranslateY = translateY(screen);
		float fromLeft = fromTranslateX + screen.frameLeft * fromScaleX;
		float fromTop = fromTranslateY + screen.frameTop * fromScaleY;
		float fromRight = fromTranslateX + screen.frameRight * fromScaleX;
		float fromBottom = fromTranslateY + screen.frameBottom * fromScaleY;
		int frameW = Math.max(1, screen.frameRight - screen.frameLeft);
		int frameH = Math.max(1, screen.frameBottom - screen.frameTop);
		float targetScaleX = Math.max(0.01F, (targetRight - targetLeft) / frameW);
		float targetScaleY = Math.max(0.01F, (targetBottom - targetTop) / frameH);
		float targetTranslateX = targetLeft - screen.frameLeft * targetScaleX;
		float targetTranslateY = targetTop - screen.frameTop * targetScaleY;
		if (!UiAnimations.enabled()
			|| (Math.abs(fromLeft - targetLeft) < 0.5F
				&& Math.abs(fromTop - targetTop) < 0.5F
				&& Math.abs(fromRight - targetRight) < 0.5F
				&& Math.abs(fromBottom - targetBottom) < 0.5F)) {
			reset(screen);
			if (finalChange != null) {
				finalChange.run();
			}
			return;
		}
		screen.scaleAnimFromScaleX = fromScaleX;
		screen.scaleAnimFromScaleY = fromScaleY;
		screen.scaleAnimFromTranslateX = fromTranslateX;
		screen.scaleAnimFromTranslateY = fromTranslateY;
		screen.scaleAnimToScaleX = targetScaleX;
		screen.scaleAnimToScaleY = targetScaleY;
		screen.scaleAnimToTranslateX = targetTranslateX;
		screen.scaleAnimToTranslateY = targetTranslateY;
		screen.pendingUiScaleChange = finalChange;
		screen.deferredRefreshAtMs = 0L;
		screen.scaleAnimStartMs = System.currentTimeMillis();
		screen.scaleAnimActive = true;
	}

	private static void reset(SettingsScreen screen) {
		screen.scaleAnimActive = false;
		screen.scaleAnimStartMs = 0L;
		screen.scaleAnimFromScaleX = screen.screenScale;
		screen.scaleAnimFromScaleY = screen.screenScale;
		screen.scaleAnimFromTranslateX = 0.0F;
		screen.scaleAnimFromTranslateY = 0.0F;
		screen.scaleAnimToScaleX = screen.screenScale;
		screen.scaleAnimToScaleY = screen.screenScale;
		screen.scaleAnimToTranslateX = 0.0F;
		screen.scaleAnimToTranslateY = 0.0F;
		screen.pendingUiScaleChange = null;
	}

	private static float ease(SettingsScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return 1.0F;
		}
		long elapsed = System.currentTimeMillis() - screen.scaleAnimStartMs;
		float t = Mth.clamp((float) elapsed / (float) SettingsScreen.SCALE_ANIM_DURATION_MS, 0.0F, 1.0F);
		if (t >= 1.0F) {
			if (screen.pendingUiScaleChange == null) {
				screen.scaleAnimActive = false;
			}
			return 1.0F;
		}
		return smootherStep(t);
	}

	private static float smootherStep(float t) {
		float x = Mth.clamp(t, 0.0F, 1.0F);
		return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
	}

	private record Rect(float left, float top, float right, float bottom) {
	}
}
