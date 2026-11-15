package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.UiScale;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

final class SettingsFrameLayout {
	private SettingsFrameLayout() {
	}

	static Scale scale(Minecraft screenMinecraft, boolean popupLabelEditor, boolean composerPage) {
		Minecraft mc = screenMinecraft != null ? screenMinecraft : Minecraft.getInstance();
		float baseScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		if (!popupLabelEditor) {
			float screenScale = UiMenuFrameLayout.scale(mc, WaypointsClient.getConfig(), actualW, actualH);
			if (composerPage) {
				float fit = composerFitScale(screenScale, actualW, actualH);
				screenScale = UiScale.snapMenuScaleFactor(mc, fit, fit);
			}
			return new Scale(screenScale, Math.max(1, Math.round(actualW / screenScale)), Math.max(1, Math.round(actualH / screenScale)));
		}
		float desiredGuiScale = Mth.clamp(UiScale.menuTargetGuiScale(mc, WaypointsClient.getConfig()), 1.0F, 5.0F);
		float targetW;
		float targetH;
		if (desiredGuiScale >= UiScale.MENU_SCALE_LARGE) {
			targetW = 640.0F;
			targetH = 360.0F;
		} else if (desiredGuiScale > UiScale.MENU_SCALE_MEDIUM) {
			targetW = 760.0F;
			targetH = 420.0F;
		} else {
			targetW = 980.0F;
			targetH = 560.0F;
		}
		float fitScale = Math.min(1.0F, Math.min(actualW / targetW, actualH / targetH));
		float screenScale = Mth.clamp(Math.min(baseScale, fitScale), 0.25F, baseScale);
		screenScale = UiScale.snapMenuScaleFactor(mc, screenScale, screenScale);
		int width = Math.max(1, Math.round(actualW / screenScale));
		int height = Math.max(1, Math.round(actualH / screenScale));
		return new Scale(screenScale, width, height);
	}

	static float composerFitScale(float scale, int actualW, int actualH) {
		// The three composer columns need more room than ordinary Large settings rows.
		return Math.min(scale, Math.min(actualW / 800.0F, actualH / 420.0F));
	}

	static Frame frame(int width, int height, int margin) {
		return frame(width, height, margin, false);
	}

	static Frame frame(int width, int height, int margin, boolean largeUiScale) {
		UiMenuFrameLayout.Bounds bounds = UiMenuFrameLayout.bounds(width, height, largeUiScale);
		int frameLeft = bounds.left();
		int frameTop = bounds.top();
		int frameRight = frameLeft + bounds.width();
		int frameBottom = frameTop + bounds.height();
		int panelTop = frameTop + 6;
		int panelBottom = frameBottom - 6;
		int frameW = Math.max(1, frameRight - frameLeft);
		int sidebarWidth = Math.min(190, Math.max(164, frameW / 5));
		int gap = 16;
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

    static Frame labelEditorFrame(int width, int height, int margin) {
        int frameW = Math.max(1, Math.min(820, width - 64));
        int frameH = Math.max(1, Math.min(480, height - 64));
        int left = (width - frameW) / 2;
        int top = (height - frameH) / 2;
        int right = left + frameW;
        int bottom = top + frameH;
        int panelLeft = left + margin;
        int panelRight = Math.max(panelLeft + 1, right - margin);
        return new Frame(left, top, right, bottom, top + 6, bottom - 6,
            panelLeft, panelLeft, 0, panelLeft, panelRight, panelRight - panelLeft);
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







