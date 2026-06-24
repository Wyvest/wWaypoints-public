package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class WaypointListRenderUtil {
	private static final int FOLDER_ICON_TEX_SIZE = 32;
	private static final int LOCK_ICON_TEX_SIZE = 32;
	private static Boolean lockIconPresent;

	private WaypointListRenderUtil() {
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
		Identifier texture,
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
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().translate(x, y);
		guiGraphics.pose().scale(drawW / (float) textureSize, drawH / (float) textureSize);
		guiGraphics.blit(
			RenderPipelines.GUI_TEXTURED,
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
		guiGraphics.pose().popMatrix();
	}

	static void blitTintedScaledFolderIcon(
		GuiGraphics guiGraphics,
		Identifier texture,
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

	static void renderLockIcon(GuiGraphics guiGraphics, Identifier lockTexture, int x, int y, int w, int h, int tintRgb, float alpha) {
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
		int a = Math.max(0, Math.min(255, Math.round(255.0f * alpha)));
		blitTintedScaledIcon(guiGraphics, lockTexture, x, y, w, h, LOCK_ICON_TEX_SIZE, (a << 24) | rgb);
	}

}
