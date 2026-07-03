package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;

final class SettingsScaleAnimation {
	private SettingsScaleAnimation() {
	}

	static void applyUiScaleChangeAnimated(SettingsScreen screen, ModConfig cfg, float selectedScale) {
		if (screen == null || cfg == null) {
			return;
		}
		UiSurfaceScaleTransition.FrameSnapshot from = active(screen)
			? screen.scaleSurfaceTransition.currentVisualFrame()
			: captureFrame(screen);
		int actualW = actualGuiWidth(screen);
		int actualH = actualGuiHeight(screen);
		UiDropdown.closeAnyMenu();
		cancelActiveDrags(screen);
		screen.modeAnimActive = false;
		cfg.ignoreMinecraftGuiScale = true;
		cfg.waypointMenuGuiScale = UiScale.normalizeMenuReferenceScale(selectedScale);
		WaypointsClient.saveConfig();
		screen.init();
		screen.scaleSurfaceTransition.start(from, captureFrame(screen), SettingsScreen.SCALE_ANIM_DURATION_MS, actualW, actualH);
		screen.deferredRefreshAtMs = 0L;
	}

	static boolean active(SettingsScreen screen) {
		return screen != null && screen.scaleSurfaceTransition.active();
	}

	static boolean inputBlocked(SettingsScreen screen) {
		return active(screen);
	}

	static void reset(SettingsScreen screen) {
		if (screen != null) {
			screen.scaleSurfaceTransition.reset();
		}
	}

	static float renderScaleX(SettingsScreen screen) {
		return screen.screenScale;
	}

	static float renderScaleY(SettingsScreen screen) {
		return screen.screenScale;
	}

	static float translateX(SettingsScreen screen) {
		return renderTransform(screen).translateX();
	}

	static float translateY(SettingsScreen screen) {
		return renderTransform(screen).translateY();
	}

	static UiSurfaceScaleTransition.Transform renderTransform(SettingsScreen screen) {
		return screen != null ? screen.scaleSurfaceTransition.transform() : UiSurfaceScaleTransition.Transform.identity();
	}

	static UiSurfaceScaleTransition.FrameSnapshot captureFrame(SettingsScreen screen) {
		if (screen == null) {
			return UiSurfaceScaleTransition.FrameSnapshot.empty();
		}
		return UiSurfaceScaleTransition.FrameSnapshot.fromLogicalBounds(
			screen.frameLeft - 4,
			screen.frameTop - 4,
			screen.frameRight + 4,
			screen.frameBottom + 4,
			screen.screenScale
		);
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
		return new MouseButtonEvent(event.x() / screen.screenScale, event.y() / screen.screenScale, event.buttonInfo());
	}

	static double scaledMouseX(SettingsScreen screen, double mouseX) {
		return mouseX / screen.screenScale;
	}

	static double scaledMouseY(SettingsScreen screen, double mouseY) {
		return mouseY / screen.screenScale;
	}

	private static void cancelActiveDrags(SettingsScreen screen) {
		screen.composerPanActive = false;
		screen.composerDragActive = false;
		screen.composerResizeActive = false;
		screen.composerResizeHandleIdx = -1;
		screen.composerMarqueeActive = false;
		screen.composerLayerDragActive = false;
		screen.composerLayerDragMoved = false;
		screen.composerLayerDragKind = "";
		screen.stylistHsvDragSv = false;
		screen.stylistHsvDragHue = false;
		screen.pillPressGroup = SettingsPillGroup.NONE;
		screen.pillPressHoverIdx = -1;
	}
}
