package com.wwaypoints.client.screen;

import com.wwaypoints.client.SharedFolderGlintTuning;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Shared animated effects layered over existing UI texture masks. */
final class UiIconEffects {
	private UiIconEffects() {
	}

	static void renderEnchantmentGlint(
		GuiGraphics graphics,
		ResourceLocation texture,
		int x,
		int y,
		int width,
		int height,
		int textureSize,
		float alphaScale
	) {
		renderEnchantmentGlint(graphics, texture, x, y, width, height, textureSize, alphaScale, 1800L);
	}

	static void renderEnchantmentGlint(
		GuiGraphics graphics,
		ResourceLocation texture,
		int x,
		int y,
		int width,
		int height,
		int textureSize,
		float alphaScale,
		long periodMillis
	) {
		float tunedAlpha = alphaScale * SharedFolderGlintTuning.strengthScale();
		if (graphics == null || texture == null || tunedAlpha <= 0.0F) return;
		long safePeriod = Math.max(1L, periodMillis);
		double phase = (System.currentTimeMillis() % safePeriod) / (double)safePeriod;
		double wave = (Math.sin(phase * Math.PI * 2.0D) + 1.0D) * 0.5D;
		int violetAlpha = clampAlpha(Math.round((float)(30.0D + wave * 34.0D) * tunedAlpha));
		int cyanAlpha = clampAlpha(Math.round((float)(22.0D + (1.0D - wave) * 28.0D) * tunedAlpha));
		WaypointListRenderUtil.blitTintedScaledIcon(
			graphics, texture, x, y, width, height, textureSize, (violetAlpha << 24) | 0xB36CFF
		);
		WaypointListRenderUtil.blitTintedScaledIcon(
			graphics, texture, x, y, width, height, textureSize, (cyanAlpha << 24) | 0x69D8FF
		);
	}

	static void renderEnchantmentGlintText(
		GuiGraphics graphics,
		Font font,
		String text,
		int x,
		int y,
		float alphaScale
	) {
		renderEnchantmentGlintText(graphics, font, text, x, y, alphaScale, 2400L);
	}

	static void renderEnchantmentGlintText(
		GuiGraphics graphics,
		Font font,
		String text,
		int x,
		int y,
		float alphaScale,
		long periodMillis
	) {
		float tunedAlpha = alphaScale * SharedFolderGlintTuning.strengthScale();
		if (graphics == null || font == null || text == null || text.isEmpty() || tunedAlpha <= 0.0F) return;
		int width = font.width(text);
		if (width <= 0) return;
		long safePeriod = Math.max(1L, periodMillis);
		double phase = (System.currentTimeMillis() % safePeriod) / (double)safePeriod;
		int bandWidth = Math.max(12, Math.min(28, width / 3));
		double bandCenter = -bandWidth + phase * (width + bandWidth * 2.0D);
		for (int index = 0; index < text.length(); index++) {
			String prefix = text.substring(0, index);
			String glyph = text.substring(index, index + 1);
			int glyphX = x + font.width(prefix);
			int glyphWidth = Math.max(1, font.width(glyph));
			double distance = Math.abs((glyphX - x) + glyphWidth * 0.5D - bandCenter);
			double sweep = Math.max(0.0D, 1.0D - distance / bandWidth);
			if (glyph.isBlank()) continue;
			// Keep the whole label subtly enchanted while a brighter highlight travels across it.
			// This prevents short labels from looking completely unstyled between sweep passes.
			double shimmer = (Math.sin(((glyphX - x) / (double)Math.max(1, width)) * Math.PI * 2.0D
				- phase * Math.PI * 2.0D) + 1.0D) * 0.5D;
			int alpha = clampAlpha(Math.round((float)(28.0D + shimmer * 18.0D + sweep * 115.0D) * tunedAlpha));
			int rgb = sweep > 0.55D ? 0x8DEBFF : shimmer > 0.5D ? 0xC183FF : 0x75D9FF;
			graphics.drawString(font, Component.literal(glyph), glyphX, y, (alpha << 24) | rgb, false);
		}
	}

	private static int clampAlpha(int alpha) {
		return Math.max(0, Math.min(255, alpha));
	}
}
