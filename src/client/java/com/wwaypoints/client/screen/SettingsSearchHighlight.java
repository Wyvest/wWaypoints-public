package com.wwaypoints.client.screen;

/** A single clockwise lap on a one-pixel track, followed by a quiet fade. */
final class SettingsSearchHighlight {
	private SettingsSearchHighlight() {
	}

	static void render(int x, int y, int width, int height, long remainingMs, boolean animated, Fill fill) {
		render(x, y, width, height, false, false, remainingMs, animated, fill);
	}

	static void render(int x, int y, int width, int height, boolean roundTop, boolean roundBottom,
		long remainingMs, boolean animated, Fill fill) {
		if (width < 2 || height < 2 || remainingMs <= 0L) {
			return;
		}
		float elapsed = Math.max(0L, 1000L - remainingMs);
		float fade = Math.min(1.0F, remainingMs / 300.0F);
		int topCut = roundTop ? 1 : 0;
		int bottomCut = roundBottom ? 1 : 0;
		int perimeter = 2 * (width + height) - 4 - 2 * (topCut + bottomCut);
		path(x, y, width, height, topCut, bottomCut, 0, perimeter, Math.round(58 * fade) << 24 | 0xFFFFFF, fill);
		if (!animated) {
			return;
		}
		int head = Math.round(Math.min(1.0F, elapsed / 700.0F) * perimeter);
		int tail = Math.max(1, Math.round(perimeter * 0.16F));
		for (int i = 0; i < 16; i++) {
			int start = head - tail + tail * i / 16;
			int end = head - tail + tail * (i + 1) / 16;
			int alpha = Math.round(150 * (i + 1) / 16.0F * fade);
			// Let the trail grow from the starting corner instead of flashing behind it.
			start = Math.max(0, start);
			if (end > start) {
				path(x, y, width, height, topCut, bottomCut, start, end, alpha << 24 | 0xFFFFFF, fill);
			}
		}
	}

	private static void path(int x, int y, int w, int h, int topCut, int bottomCut, int start, int end, int color, Fill fill) {
		// Each corner belongs to exactly one edge, including when the trail turns.
		int topLength = w - 2 * topCut;
		int rightLength = h - 1 - bottomCut;
		int bottomLength = w - 1 - bottomCut;
		int a = Math.max(0, start);
		int b = Math.min(topLength, end);
		if (b > a) fill.draw(x + topCut + a, y, x + topCut + b, y + 1, color);
		a = Math.max(topLength, start) - topLength;
		b = Math.min(topLength + rightLength, end) - topLength;
		if (b > a) fill.draw(x + w - 1, y + 1 + a, x + w, y + 1 + b, color);
		int offset = topLength + rightLength;
		a = Math.max(offset, start) - offset;
		b = Math.min(offset + bottomLength, end) - offset;
		if (b > a) fill.draw(x + w - 1 - b, y + h - 1, x + w - 1 - a, y + h, color);
		offset += bottomLength;
		a = Math.max(offset, start) - offset;
		b = Math.min(offset + h - 2, end) - offset;
		if (b > a) fill.draw(x, y + h - 1 - b, x + 1, y + h - 1 - a, color);
	}

	record Bounds(int x, int y, int width, int height, boolean roundTop, boolean roundBottom) { }

	@FunctionalInterface
	interface Fill {
		void draw(int x0, int y0, int x1, int y1, int color);
	}
}
