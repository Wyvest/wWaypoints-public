package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.CustomIcons;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

final class WaypointIconPreviewRenderer {
	private WaypointIconPreviewRenderer() {
	}

	static void renderBox(GuiGraphics guiGraphics, int x, int y, int w, int h) {
		guiGraphics.fill(x, y, x + w, y + h, 0x32101010);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x, y, w, h, 0x45FFFFFF);
	}

	static void renderBlockStack(GuiGraphics guiGraphics, ItemStack stack, int x, int y, int w, int h) {
		if (stack != null && !stack.isEmpty()) {
			try {
				guiGraphics.renderItem(stack, x + Math.max(0, (w - 16) / 2), y + Math.max(0, (h - 16) / 2));
			} catch (Exception ignored) {
			}
		}
	}

	static void renderInitial(GuiGraphics guiGraphics, Font font, String initial, int x, int y, int w, int h) {
		int textW = font.width(initial);
		int textX = x + Math.max(0, (w - textW) / 2);
		int textY = y + Math.max(0, (h - font.lineHeight) / 2);
		guiGraphics.drawString(font, Component.literal(initial), textX, textY, 0xFFFFFFFF, false);
	}

	static void renderCustom(GuiGraphics guiGraphics, Font font, String filename, int x, int y, int boxW, int boxH) {
		ResourceLocation tex = CustomIcons.resolve(filename);
		if (tex == null || boxW <= 0 || boxH <= 0) {
			guiGraphics.drawCenteredString(font, Component.literal("?"), x + boxW / 2, y + Math.max(0, (boxH - font.lineHeight) / 2), 0xFFFF8080);
			return;
		}
		int[] dims = CustomIcons.pixelSize(filename);
		int texW = dims != null ? dims[0] : boxW;
		int texH = dims != null ? dims[1] : boxH;
		float fit = Math.min(boxW / (float)Math.max(1, texW), boxH / (float)Math.max(1, texH));
		int drawW = Math.max(1, Math.round(texW * fit));
		int drawH = Math.max(1, Math.round(texH * fit));
		int drawX = x + Math.max(0, (boxW - drawW) / 2);
		int drawY = y + Math.max(0, (boxH - drawH) / 2);
		com.wwaypoints.client.compat.GuiCompat.blit(guiGraphics, tex, drawX, drawY, 0.0F, 0.0F, drawW, drawH, texW, texH, texW, texH);
	}
}







