package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.UiScale;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

final class SettingsFrameLayout {
	private SettingsFrameLayout() {
	}

	static Scale scale(Minecraft screenMinecraft) {
		Minecraft mc = screenMinecraft != null ? screenMinecraft : Minecraft.getInstance();
		float baseScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		float desiredGuiScale = Mth.clamp(UiScale.menuTargetGuiScale(mc, WaypointsClient.getConfig()), 1.0F, 5.0F);
		final float targetW = desiredGuiScale >= 3.0F ? 640.0F : 980.0F;
		final float targetH = desiredGuiScale >= 3.0F ? 360.0F : 560.0F;
		float fitScale = Math.min(1.0F, Math.min(actualW / targetW, actualH / targetH));
		float screenScale = Mth.clamp(Math.min(baseScale, fitScale), 0.25F, baseScale);
		double actualGuiScale = mc.getWindow().getGuiScale();
		if (actualGuiScale > 0.0) {
			int effectivePx = Math.max(1, Math.round(screenScale * (float)actualGuiScale));
			float snappedScale = (float)(effectivePx / actualGuiScale);
			screenScale = Mth.clamp(snappedScale, 0.25F, baseScale);
		}
		int width = Math.max(1, Math.round(actualW / screenScale));
		int height = Math.max(1, Math.round(actualH / screenScale));
		return new Scale(screenScale, width, height);
	}

	static Frame frame(boolean windowedMode, int width, int height, int margin) {
		int frameLeft;
		int frameTop;
		int frameRight;
		int frameBottom;
		if (windowedMode) {
			int minDim = Math.min(width, height);
			int windowMargin = Math.max(8, Math.min(24, minDim / 18));
			int wWin = Math.min(width - windowMargin * 2, 920);
			int hWin = Math.min(height - windowMargin * 2, 560);
			frameLeft = (width - wWin) / 2;
			frameTop = (height - hWin) / 2;
			frameRight = frameLeft + wWin;
			frameBottom = frameTop + hWin;
		} else {
			frameLeft = 0;
			frameTop = 0;
			frameRight = width;
			frameBottom = height;
		}
		int panelTop = frameTop + 6;
		int panelBottom = frameBottom - 6;
		int frameW = Math.max(1, frameRight - frameLeft);
		int sidebarWidth = Math.min(190, Math.max(130, frameW / 6));
		int gap = 8;
		int sidebarLeft = frameLeft + margin;
		int sidebarRight = sidebarLeft + sidebarWidth;
		int panelLeft = sidebarRight + gap;
		int panelRight = Math.max(panelLeft + 1, frameRight - margin);
		int panelWidth = Math.max(1, panelRight - panelLeft);
		return new Frame(
			frameLeft,
			frameTop,
			frameRight,
			frameBottom,
			panelTop,
			panelBottom,
			sidebarLeft,
			sidebarRight,
			sidebarWidth,
			panelLeft,
			panelRight,
			panelWidth
		);
	}

	record Scale(float screenScale, int width, int height) {
	}

	record Frame(
		int frameLeft,
		int frameTop,
		int frameRight,
		int frameBottom,
		int panelTop,
		int panelBottom,
		int sidebarLeft,
		int sidebarRight,
		int sidebarWidth,
		int panelLeft,
		int panelRight,
		int panelWidth
	) {
	}

}







