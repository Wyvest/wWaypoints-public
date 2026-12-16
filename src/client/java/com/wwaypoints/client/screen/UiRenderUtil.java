package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

final class UiRenderUtil {
	private UiRenderUtil() {
	}

	// The bitmap font's line height includes two rows of line spacing.
	static int centeredTextY(int top, int height, int lineHeight) {
		return top + Math.max(0, (height - lineHeight + 3) / 2);
	}

	static String ellipsize(Font font, String text, int width) {
		if (width <= 0) return "";
		if (font.width(text) <= width) return text;
		String suffix = "\u2026";
		int suffixWidth = font.width(suffix);
		return width >= suffixWidth ? font.plainSubstrByWidth(text, width - suffixWidth) + suffix
			: font.plainSubstrByWidth(text, width);
	}

	static List<FormattedCharSequence> wrapWithEllipsis(Font font, String text, int width, int maxLines) {
		var lines = font.getSplitter().splitLines(Component.literal(text), width, Style.EMPTY);
		int count = Math.min(lines.size(), maxLines);
		List<FormattedCharSequence> visible = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			//? if >=26.4 {
			/*String line = lines.get(i).getString(Integer.MAX_VALUE);
			*///?} else {
			String line = lines.get(i).getString();
			//?}
			if (i == count - 1 && count < lines.size()) line = ellipsize(font, line + "\u2026", width);
			visible.add(Component.literal(line).getVisualOrderText());
		}
		return visible;
	}

	static void renderControl(GuiGraphics graphics, int x, int y, int width, int height, int background, int border) {
		graphics.fill(x, y, x + width, y + height, background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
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

	static void fillRounded(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
		if (g == null || x1 <= x0 || y1 <= y0) {
			return;
		}
		g.fill(x0 + 1, y0, x1 - 1, y1, color);
		g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
		g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
	}

	static void outlineRounded(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
		if (g == null || x1 <= x0 + 1 || y1 <= y0 + 1) {
			return;
		}
		g.fill(x0 + 1, y0, x1 - 1, y0 + 1, color);
		g.fill(x0 + 1, y1 - 1, x1 - 1, y1, color);
		g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
		g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
	}

	static int argbLerp(int a, int b, float t) {
		if (t <= 0.0F) {
			return a;
		}
		if (t >= 1.0F) {
			return b;
		}
		int aa = a >>> 24 & 0xFF;
		int ar = a >>> 16 & 0xFF;
		int ag = a >>> 8 & 0xFF;
		int ab = a & 0xFF;
		int ba = b >>> 24 & 0xFF;
		int br = b >>> 16 & 0xFF;
		int bg = b >>> 8 & 0xFF;
		int bb = b & 0xFF;
		int oa = aa + Math.round((ba - aa) * t);
		int or = ar + Math.round((br - ar) * t);
		int og = ag + Math.round((bg - ag) * t);
		int ob = ab + Math.round((bb - ab) * t);
		return oa << 24 | or << 16 | og << 8 | ob;
	}

	static float overlapRatio(int rx0, int ry0, int rx1, int ry1, float ix0, float iy0, float ix1, float iy1) {
		float ox0 = Math.max((float)rx0, ix0);
		float ox1 = Math.min((float)rx1, ix1);
		float oy0 = Math.max((float)ry0, iy0);
		float oy1 = Math.min((float)ry1, iy1);
		float ow = Math.max(0.0F, ox1 - ox0);
		float oh = Math.max(0.0F, oy1 - oy0);
		float area = Math.max(1.0F, (float)(rx1 - rx0) * (ry1 - ry0));
		float t = ow * oh / area;
		return t < 0.0F ? 0.0F : (t > 1.0F ? 1.0F : t);
	}

	static int clampInt(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
