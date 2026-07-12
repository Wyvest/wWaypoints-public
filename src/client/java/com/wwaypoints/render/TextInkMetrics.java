package com.wwaypoints.render;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;

final class TextInkMetrics {
	private TextInkMetrics() {
	}

	static TextInkBounds measureTextInkBounds(Font font, String text, boolean includeShadow) {
		if (font == null || text == null || text.isEmpty()) {
			return new TextInkBounds(0, 0, 1, 1);
		}
		ScreenRectangle rawBounds;
		try {
			// PreparedText uses the active font provider and therefore stays in sync with
			// resource-pack/font reloads. Reading ascii.png directly can describe a texture
			// that the active font does not use, and caching it across reloads compounds the
			// mismatch.
			Font.PreparedText prepared = font.prepareText(text, 0.0F, 0.0F, 0xFFFFFFFF, false, 0);
			rawBounds = prepared != null ? prepared.bounds() : null;
		} catch (Throwable ignored) {
			rawBounds = null;
		}
		if (rawBounds == null) {
			return fallbackTextInkBounds(font.width(text), font.lineHeight, includeShadow);
		}
		int left = rawBounds.left();
		int top = rawBounds.top();
		int right = rawBounds.right();
		int bottom = rawBounds.bottom();
		if (includeShadow) {
			right = Math.max(right, rawBounds.right() + 1);
			bottom = Math.max(bottom, rawBounds.bottom() + 1);
		}
		return new TextInkBounds(left, top, right, bottom);
	}

	static TextInkBounds fallbackTextInkBounds(int advance, int lineHeight, boolean includeShadow) {
		int width = Math.max(1, advance);
		int height = Math.max(1, lineHeight);
		int shadowExtra = includeShadow ? 1 : 0;
		return new TextInkBounds(0, 0, width + shadowExtra, height + shadowExtra);
	}
}
