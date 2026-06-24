package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

final class HsvPickerRenderer {
	private static final int[] HUE_STOPS = {
		0xFFFF0000,
		0xFFFFFF00,
		0xFF00FF00,
		0xFF00FFFF,
		0xFF0000FF,
		0xFFFF00FF,
		0xFFFF0000
	};

	private HsvPickerRenderer() {
	}

	static void render(GuiGraphics g, int squareX, int squareY, int size, int hueX, int hueY, int hueW, float hueDeg, float saturation, float value) {
		render(g, squareX, squareY, size, hueX, hueY, hueW, hueDeg, saturation, value, false);
	}

	static void render(GuiGraphics g, int squareX, int squareY, int size, int hueX, int hueY, int hueW, float hueDeg, float saturation, float value, boolean strongHueMarker) {
		renderSaturationValueSquare(g, squareX, squareY, size, hueDeg, saturation, value);
		renderHueRail(g, hueX, hueY, Math.max(10, hueW), size, hueDeg, strongHueMarker);
	}

	private static void renderSaturationValueSquare(GuiGraphics g, int x, int y, int size, float hueDeg, float saturation, float value) {
		int hueRgb = ColorUtil.hsvToRgb(hueDeg, 1.0f, 1.0f) & 0xFFFFFF;
		g.fill(x, y, x + size, y + size, 0xFF000000 | hueRgb);

		int strips = Math.min(64, size);
		int stripW = Math.max(1, size / strips);
		for (int i = 0; i < strips; i++) {
			int x0 = x + i * stripW;
			int x1 = (i == strips - 1) ? (x + size) : Math.min(x + size, x0 + stripW);
			float t = strips <= 1 ? 1.0f : (float)i / (float)(strips - 1);
			int a = Mth.clamp(Math.round(255.0f * (1.0f - t)), 0, 255);
			g.fill(x0, y, x1, y + size, (a << 24) | 0xFFFFFF);
		}
		g.fillGradient(x, y, x + size, y + size, 0x00000000, 0xFF000000);
		g.renderOutline(x, y, size, size, 0x80FFFFFF);

		int selX = x + Math.round(Mth.clamp(saturation, 0.0f, 1.0f) * (size - 1));
		int selY = y + Math.round(Mth.clamp(1.0f - value, 0.0f, 1.0f) * (size - 1));
		g.fill(selX - 3, selY - 3, selX + 4, selY + 4, 0xFFFFFFFF);
		g.fill(selX - 2, selY - 2, selX + 3, selY + 3, 0xFF000000);
	}

	private static void renderHueRail(GuiGraphics g, int hueX, int hueY, int hueW, int size, float hueDeg, boolean strongHueMarker) {
		int segH = Math.max(1, size / 6);
		for (int i = 0; i < 6; i++) {
			int y0 = hueY + i * segH;
			int y1 = (i == 5) ? (hueY + size) : Math.min(hueY + size, y0 + segH);
			g.fillGradient(hueX, y0, hueX + hueW, y1, HUE_STOPS[i], HUE_STOPS[i + 1]);
		}
		g.renderOutline(hueX, hueY, hueW, size, 0x80FFFFFF);

		float hueNorm = (hueDeg % 360.0f) / 360.0f;
		if (hueNorm < 0.0f) hueNorm += 1.0f;
		int markerY = hueY + Math.round(hueNorm * (size - 1));
		if (strongHueMarker) {
			g.fill(hueX - 2, markerY - 2, hueX + hueW + 2, markerY + 3, 0xFFFFFFFF);
			g.fill(hueX - 1, markerY - 1, hueX + hueW + 1, markerY + 2, 0xFF000000);
		} else {
			g.fill(hueX - 2, markerY - 1, hueX + hueW + 2, markerY + 2, 0xFFFFFFFF);
		}
	}
}
