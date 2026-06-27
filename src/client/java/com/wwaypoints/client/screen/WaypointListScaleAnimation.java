package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;

final class WaypointListScaleAnimation {
	private WaypointListScaleAnimation() {
	}

	static boolean active(WaypointListScreen screen) {
		return screen != null && screen.scaleSurfaceTransition.active();
	}

	static boolean inputBlocked(WaypointListScreen screen) {
		return active(screen);
	}

	static void reset(WaypointListScreen screen) {
		if (screen != null) {
			screen.scaleSurfaceTransition.reset();
		}
	}

	static void startFromFrame(WaypointListScreen screen, UiSurfaceScaleTransition.FrameSnapshot from, boolean allowAnimation) {
		if (!allowAnimation) {
			reset(screen);
			return;
		}
		screen.scaleSurfaceTransition.start(from, captureFrame(screen), WaypointListScreen.SCALE_ANIM_DURATION_MS, actualGuiWidth(screen), actualGuiHeight(screen));
	}

	static UiSurfaceScaleTransition.FrameSnapshot currentFrame(WaypointListScreen screen) {
		return active(screen) ? screen.scaleSurfaceTransition.currentVisualFrame() : captureFrame(screen);
	}

	static UiSurfaceScaleTransition.FrameSnapshot captureFrame(WaypointListScreen screen) {
		if (screen == null) {
			return UiSurfaceScaleTransition.FrameSnapshot.empty();
		}
		return UiSurfaceScaleTransition.FrameSnapshot.fromLogicalRect(
			screen.windowLeft,
			screen.windowTop,
			screen.windowWidth,
			screen.windowHeight,
			screen.screenScale
		);
	}

	static UiSurfaceScaleTransition.Transform renderTransform(WaypointListScreen screen) {
		return screen != null ? screen.scaleSurfaceTransition.transform() : UiSurfaceScaleTransition.Transform.identity();
	}

	static float renderScaleX(WaypointListScreen screen) {
		return screen.screenScale;
	}

	static float renderScaleY(WaypointListScreen screen) {
		return screen.screenScale;
	}

	static float translateX(WaypointListScreen screen) {
		return renderTransform(screen).translateX();
	}

	static float translateY(WaypointListScreen screen) {
		return renderTransform(screen).translateY();
	}

	static MouseButtonEvent scaleMouseEvent(WaypointListScreen screen, MouseButtonEvent event) {
		return new MouseButtonEvent(event.x() / screen.screenScale, event.y() / screen.screenScale, event.buttonInfo());
	}

	static double scaledMouseX(WaypointListScreen screen, double mouseX) {
		return mouseX / screen.screenScale;
	}

	static double scaledMouseY(WaypointListScreen screen, double mouseY) {
		return mouseY / screen.screenScale;
	}

	static int actualGuiWidth(WaypointListScreen screen) {
		Minecraft mc = screen.minecraftClient() != null ? screen.minecraftClient() : Minecraft.getInstance();
		return mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : Math.max(1, Math.round(screen.width * screen.screenScale));
	}

	static int actualGuiHeight(WaypointListScreen screen) {
		Minecraft mc = screen.minecraftClient() != null ? screen.minecraftClient() : Minecraft.getInstance();
		return mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : Math.max(1, Math.round(screen.height * screen.screenScale));
	}
}
