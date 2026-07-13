package com.wwaypoints.render;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;

final class TextInkMetrics {
	private static final int ASCII_FONT_COLUMNS = 16;
	private static final int ASCII_FONT_ROWS = 16;
	private static final int ASCII_FONT_CELL_PX = 8;
	private static final Identifier ASCII_FONT_TEXTURE = Identifier.fromNamespaceAndPath("minecraft", "textures/font/ascii.png");
	private static volatile GlyphInkMetric[] ASCII_GLYPH_INK_METRICS;

	private TextInkMetrics() {
	}

	static TextInkBounds measureTextInkBounds(Font font, String text, boolean includeShadow) {
		if (font == null || text == null || text.isEmpty()) {
			return new TextInkBounds(0, 0, 1, 1);
		}
		TextInkBounds bitmapBounds = measureAsciiBitmapTextInkBounds(font, text, includeShadow);
		if (bitmapBounds != null) {
			return bitmapBounds;
		}
		ScreenRectangle rawBounds;
		try {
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

	private static TextInkBounds measureAsciiBitmapTextInkBounds(Font font, String text, boolean includeShadow) {
		GlyphInkMetric[] metrics = asciiGlyphInkMetrics();
		if (metrics == null) {
			return null;
		}
		int left = Integer.MAX_VALUE;
		int top = Integer.MAX_VALUE;
		int right = Integer.MIN_VALUE;
		int bottom = Integer.MIN_VALUE;
		boolean anyVisible = false;

		for (int charOffset = 0; charOffset < text.length();) {
			int cp = text.codePointAt(charOffset);
			if (cp < 0 || cp >= metrics.length) {
				return null;
			}
			GlyphInkMetric metric = metrics[cp];
			if (metric == null) {
				return null;
			}
			if (metric.visible) {
				String prefix = text.substring(0, charOffset);
				int glyphX = font.width(prefix);
				left = Math.min(left, glyphX + metric.left);
				top = Math.min(top, metric.top);
				right = Math.max(right, glyphX + metric.right);
				bottom = Math.max(bottom, metric.bottom);
				anyVisible = true;
			}
			charOffset += Character.charCount(cp);
		}

		if (!anyVisible) {
			return new TextInkBounds(0, 0, 1, 1);
		}
		if (includeShadow) {
			right += 1;
			bottom += 1;
		}
		return new TextInkBounds(left, top, right, bottom);
	}

	private static GlyphInkMetric[] asciiGlyphInkMetrics() {
		GlyphInkMetric[] existing = ASCII_GLYPH_INK_METRICS;
		if (existing != null) {
			return existing.length == 0 ? null : existing;
		}
		synchronized (TextInkMetrics.class) {
			existing = ASCII_GLYPH_INK_METRICS;
			if (existing != null) {
				return existing.length == 0 ? null : existing;
			}
			GlyphInkMetric[] loaded = loadAsciiGlyphInkMetrics();
			ASCII_GLYPH_INK_METRICS = loaded != null ? loaded : new GlyphInkMetric[0];
			return loaded;
		}
	}

	private static GlyphInkMetric[] loadAsciiGlyphInkMetrics() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getResourceManager() == null) {
			return null;
		}
		try {
			java.util.Optional<Resource> resource = mc.getResourceManager().getResource(ASCII_FONT_TEXTURE);
			if (resource.isEmpty()) {
				return null;
			}
			try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
				if (image.getWidth() < ASCII_FONT_COLUMNS * ASCII_FONT_CELL_PX || image.getHeight() < ASCII_FONT_ROWS * ASCII_FONT_CELL_PX) {
					return null;
				}
				GlyphInkMetric[] metrics = new GlyphInkMetric[256];
				for (int cp = 0; cp < metrics.length; cp++) {
					int cellX = cp % ASCII_FONT_COLUMNS * ASCII_FONT_CELL_PX;
					int cellY = cp / ASCII_FONT_COLUMNS * ASCII_FONT_CELL_PX;
					int left = ASCII_FONT_CELL_PX;
					int top = ASCII_FONT_CELL_PX;
					int right = 0;
					int bottom = 0;
					for (int y = 0; y < ASCII_FONT_CELL_PX; y++) {
						for (int x = 0; x < ASCII_FONT_CELL_PX; x++) {
							if (Byte.toUnsignedInt(image.getLuminanceOrAlpha(cellX + x, cellY + y)) > 0) {
								left = Math.min(left, x);
								top = Math.min(top, y);
								right = Math.max(right, x + 1);
								bottom = Math.max(bottom, y + 1);
							}
						}
					}
					boolean visible = right > left && bottom > top;
					metrics[cp] = visible ? new GlyphInkMetric(left, top, right, bottom, true) : new GlyphInkMetric(0, 0, 0, 0, false);
				}
				return metrics;
			}
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static final class GlyphInkMetric {
		private final int left;
		private final int top;
		private final int right;
		private final int bottom;
		private final boolean visible;

		private GlyphInkMetric(int left, int top, int right, int bottom, boolean visible) {
			this.left = left;
			this.top = top;
			this.right = Math.max(left, right);
			this.bottom = Math.max(top, bottom);
			this.visible = visible;
		}
	}
}
