package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class WaypointListRenderUtil {
	private static final int FOLDER_ICON_TEX_SIZE = 16;
	private static final int LOCK_ICON_TEX_SIZE = 16;
	private static Boolean lockIconPresent;

	private WaypointListRenderUtil() {
	}

	static int desaturatedGray(int rgb) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		int lum = Math.round(r * 0.299f + g * 0.587f + b * 0.114f);
		lum = Mth.clamp(lum, 36, 205);
		return (lum << 16) | (lum << 8) | lum;
	}

	static boolean isOpacityPercentText(String value) {
		if (value == null || value.length() > 3) {
			return false;
		}
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c < '0' || c > '9') {
				return false;
			}
		}
		return true;
	}

	static void blitTintedScaledIcon(
		GuiGraphics guiGraphics,
		ResourceLocation texture,
		int x,
		int y,
		int drawW,
		int drawH,
		int textureSize,
		int tintArgb
	) {
		if (guiGraphics == null || texture == null || drawW <= 0 || drawH <= 0 || textureSize <= 0) {
			return;
		}
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(x, y);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(drawW / (float) textureSize, drawH / (float) textureSize);
		com.wwaypoints.client.compat.GuiCompat.blit(
			guiGraphics,
			texture,
			0,
			0,
			0.0f,
			0.0f,
			textureSize,
			textureSize,
			textureSize,
			textureSize,
			tintArgb
		);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	static void blitTintedScaledFolderIcon(
		GuiGraphics guiGraphics,
		ResourceLocation texture,
		int x,
		int y,
		int drawW,
		int drawH,
		int tintArgb
	) {
		if (guiGraphics == null || texture == null || drawW <= 0 || drawH <= 0) {
			return;
		}
		blitTintedScaledIcon(guiGraphics, texture, x, y, drawW, drawH, FOLDER_ICON_TEX_SIZE, tintArgb);
	}

	static void blitAnalogousGradientFolderIcon(
		GuiGraphics guiGraphics,
		ResourceLocation texture,
		int x,
		int y,
		int drawW,
		int drawH,
		int baseTintArgb
	) {
		if (guiGraphics == null || texture == null || drawW <= 0 || drawH <= 0) {
			return;
		}
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(x, y);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(
			drawW / (float)FOLDER_ICON_TEX_SIZE,
			drawH / (float)FOLDER_ICON_TEX_SIZE
		);
		for (int column = 0; column < FOLDER_ICON_TEX_SIZE; column++) {
			int tint = SharedFolderVisuals.analogousGradientArgb(
				baseTintArgb,
				column / (float)(FOLDER_ICON_TEX_SIZE - 1)
			);
			com.wwaypoints.client.compat.GuiCompat.blit(
				guiGraphics,
				texture,
				column,
				0,
				column,
				0.0F,
				1,
				FOLDER_ICON_TEX_SIZE,
				FOLDER_ICON_TEX_SIZE,
				FOLDER_ICON_TEX_SIZE,
				tint
			);
		}
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	static void renderLockIcon(GuiGraphics guiGraphics, ResourceLocation lockTexture, int x, int y, int w, int h, int tintRgb, float alpha) {
		if (guiGraphics == null || lockTexture == null || w <= 0 || h <= 0) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		if (lockIconPresent == null || !lockIconPresent) {
			try {
				lockIconPresent = mc.getResourceManager().getResource(lockTexture).isPresent();
			} catch (Throwable t) {
				lockIconPresent = false;
			}
		}
		if (!lockIconPresent) {
			return;
		}
		int rgb = tintRgb & 0xFFFFFF;
		int a = ColorUtil.clampChannel(Math.round(255.0f * alpha));
		blitTintedScaledIcon(guiGraphics, lockTexture, x, y, w, h, LOCK_ICON_TEX_SIZE, (a << 24) | rgb);
	}

}
