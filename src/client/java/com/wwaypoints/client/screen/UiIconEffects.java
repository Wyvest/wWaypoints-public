package com.wwaypoints.client.screen;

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
		if (graphics == null || texture == null || alphaScale <= 0.0F) return;
		double phase = (System.currentTimeMillis() % 1800L) / 1800.0D;
		double wave = (Math.sin(phase * Math.PI * 2.0D) + 1.0D) * 0.5D;
		int violetAlpha = Math.round((float)(30.0D + wave * 34.0D) * alphaScale);
		int cyanAlpha = Math.round((float)(22.0D + (1.0D - wave) * 28.0D) * alphaScale);
		WaypointListRenderUtil.blitTintedScaledIcon(
			graphics, texture, x, y, width, height, textureSize, (violetAlpha << 24) | 0xB36CFF
		);
		WaypointListRenderUtil.blitTintedScaledIcon(
			graphics, texture, x, y, width, height, textureSize, (cyanAlpha << 24) | 0x69D8FF
		);
	}
}
