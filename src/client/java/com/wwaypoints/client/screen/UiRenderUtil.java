package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

final class UiRenderUtil {
	private UiRenderUtil() {
	}

	static void renderCleanOutline(GuiGraphics guiGraphics, int x, int y, int w, int h, int color) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int x2 = x + w;
		int y2 = y + h;
		guiGraphics.fill(x, y, x2, y + 1, color);
		guiGraphics.fill(x, y2 - 1, x2, y2, color);
		if (h > 2) {
			guiGraphics.fill(x, y + 1, x + 1, y2 - 1, color);
			guiGraphics.fill(x2 - 1, y + 1, x2, y2 - 1, color);
		}
	}

	static void renderThickOutline(GuiGraphics guiGraphics, int x, int y, int w, int h, int color, int thickness) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int t = Math.max(1, thickness);
		int x2 = x + w;
		int y2 = y + h;
		guiGraphics.fill(x, y, x2, Math.min(y2, y + t), color);
		guiGraphics.fill(x, Math.max(y, y2 - t), x2, y2, color);
		guiGraphics.fill(x, y, Math.min(x2, x + t), y2, color);
		guiGraphics.fill(Math.max(x, x2 - t), y, x2, y2, color);
	}
}
