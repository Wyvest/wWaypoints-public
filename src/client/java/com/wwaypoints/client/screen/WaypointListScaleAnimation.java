package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;

final class WaypointListScaleAnimation {
	private WaypointListScaleAnimation() {
	}

	static Rect currentWindowRect(WaypointListScreen screen) {
		float scaleX = renderScaleX(screen);
		float scaleY = renderScaleY(screen);
		float translateX = translateX(screen);
		float translateY = translateY(screen);
		return new Rect(
			translateX + screen.windowLeft * scaleX,
			translateY + screen.windowTop * scaleY,
			translateX + (screen.windowLeft + screen.windowWidth) * scaleX,
			translateY + (screen.windowTop + screen.windowHeight) * scaleY
		);
	}

	static void startFromRect(WaypointListScreen screen, Rect from, boolean allowAnimation) {
		int frameW = Math.max(1, screen.windowWidth);
		int frameH = Math.max(1, screen.windowHeight);
		float fromScaleX = Math.max(0.01F, (from.right() - from.left()) / frameW);
		float fromScaleY = Math.max(0.01F, (from.bottom() - from.top()) / frameH);
		float fromTranslateX = from.left() - screen.windowLeft * fromScaleX;
		float fromTranslateY = from.top() - screen.windowTop * fromScaleY;
		if (!allowAnimation
			|| !UiAnimations.enabled()
			|| (Math.abs(fromScaleX - screen.screenScale) < 0.001F
				&& Math.abs(fromScaleY - screen.screenScale) < 0.001F
				&& Math.abs(fromTranslateX) < 0.5F
				&& Math.abs(fromTranslateY) < 0.5F)) {
			screen.scaleAnimActive = false;
			screen.scaleAnimStartMs = 0L;
			screen.scaleAnimFromScaleX = screen.screenScale;
			screen.scaleAnimFromScaleY = screen.screenScale;
			screen.scaleAnimFromTranslateX = 0.0F;
			screen.scaleAnimFromTranslateY = 0.0F;
			return;
		}
		screen.scaleAnimFromScaleX = fromScaleX;
		screen.scaleAnimFromScaleY = fromScaleY;
		screen.scaleAnimFromTranslateX = fromTranslateX;
		screen.scaleAnimFromTranslateY = fromTranslateY;
		screen.scaleAnimStartMs = System.currentTimeMillis();
		screen.scaleAnimActive = true;
	}

	static float renderScaleX(WaypointListScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return screen.screenScale;
		}
		return Mth.lerp(ease(screen), screen.scaleAnimFromScaleX, screen.screenScale);
	}

	static float renderScaleY(WaypointListScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return screen.screenScale;
		}
		return Mth.lerp(ease(screen), screen.scaleAnimFromScaleY, screen.screenScale);
	}

	static float translateX(WaypointListScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return 0.0F;
		}
		return Mth.lerp(ease(screen), screen.scaleAnimFromTranslateX, 0.0F);
	}

	static float translateY(WaypointListScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return 0.0F;
		}
		return Mth.lerp(ease(screen), screen.scaleAnimFromTranslateY, 0.0F);
	}

	static MouseButtonEvent scaleMouseEvent(WaypointListScreen screen, MouseButtonEvent event) {
		return new MouseButtonEvent(
			(event.x() - translateX(screen)) / renderScaleX(screen),
			(event.y() - translateY(screen)) / renderScaleY(screen),
			event.buttonInfo()
		);
	}

	static double scaledMouseX(WaypointListScreen screen, double mouseX) {
		return (mouseX - translateX(screen)) / renderScaleX(screen);
	}

	static double scaledMouseY(WaypointListScreen screen, double mouseY) {
		return (mouseY - translateY(screen)) / renderScaleY(screen);
	}

	static int actualGuiWidth(WaypointListScreen screen) {
		Minecraft mc = screen.minecraftClient() != null ? screen.minecraftClient() : Minecraft.getInstance();
		return mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : Math.max(1, Math.round(screen.width * screen.screenScale));
	}

	static int actualGuiHeight(WaypointListScreen screen) {
		Minecraft mc = screen.minecraftClient() != null ? screen.minecraftClient() : Minecraft.getInstance();
		return mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : Math.max(1, Math.round(screen.height * screen.screenScale));
	}

	private static float ease(WaypointListScreen screen) {
		if (!screen.scaleAnimActive || !UiAnimations.enabled()) {
			return 1.0F;
		}
		long elapsed = System.currentTimeMillis() - screen.scaleAnimStartMs;
		float t = Mth.clamp((float) elapsed / (float) WaypointListScreen.SCALE_ANIM_DURATION_MS, 0.0F, 1.0F);
		if (t >= 1.0F) {
			screen.scaleAnimActive = false;
			return 1.0F;
		}
		return smootherStep(t);
	}

	private static float smootherStep(float t) {
		float x = Mth.clamp(t, 0.0F, 1.0F);
		return x * x * x * (x * (x * 6.0F - 15.0F) + 10.0F);
	}

	record Rect(float left, float top, float right, float bottom) {
		static Rect empty() {
			return new Rect(0.0F, 0.0F, 0.0F, 0.0F);
		}
	}
}
