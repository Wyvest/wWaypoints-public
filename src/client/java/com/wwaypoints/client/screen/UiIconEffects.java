package com.wwaypoints.client.screen;

import com.wwaypoints.client.SharedFolderGlintTuning;
import net.minecraft.client.gui.GuiGraphics;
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
		float tunedAlpha = alphaScale * SharedFolderGlintTuning.strengthScale();
		if (graphics == null || texture == null || tunedAlpha <= 0.0F) return;
		double phase = (System.currentTimeMillis() % 1800L) / 1800.0D;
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

	static void renderSharedFolderRowGlint(
		GuiGraphics graphics,
		int x,
		int y,
		int width,
		int height,
		float alphaScale
	) {
		float tunedAlpha = alphaScale * SharedFolderGlintTuning.strengthScale();
		if (graphics == null || width <= 0 || height <= 0 || tunedAlpha <= 0.0F) return;
		double phase = (System.currentTimeMillis() % 2200L) / 2200.0D;
		int baseAlpha = clampAlpha(Math.round(7.0F * tunedAlpha));
		graphics.fill(x, y, x + width, y + height, (baseAlpha << 24) | 0x8B5CFF);

		int bandWidth = Math.max(14, Math.min(32, width / 5));
		int bandX = x - bandWidth + (int)Math.round(phase * (width + bandWidth * 2.0D));
		int bandLeft = Math.max(x, bandX);
		int bandRight = Math.min(x + width, bandX + bandWidth);
		if (bandRight > bandLeft) {
			int bandAlpha = clampAlpha(Math.round(24.0F * tunedAlpha));
			graphics.fill(bandLeft, y, bandRight, y + height, (bandAlpha << 24) | 0xB36CFF);
			int shineLeft = Math.max(x, bandX + bandWidth / 3);
			int shineRight = Math.min(x + width, shineLeft + Math.max(2, bandWidth / 5));
			if (shineRight > shineLeft) {
				int shineAlpha = clampAlpha(Math.round(20.0F * tunedAlpha));
				graphics.fill(shineLeft, y, shineRight, y + height, (shineAlpha << 24) | 0x69D8FF);
			}
		}
	}

	private static int clampAlpha(int alpha) {
		return Math.max(0, Math.min(255, alpha));
	}
}
