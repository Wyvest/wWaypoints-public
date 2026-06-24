package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
final class OffsetEditBox extends EditBox {
	private final int textYOffset;
	boolean glassyChrome;
	boolean compactChrome;

	OffsetEditBox(Font font, int x, int y, int width, int height, Component message, int textYOffset) {
		super(font, x, y, width, height, message);
		this.textYOffset = textYOffset;
	}

	OffsetEditBox withUiChrome() {
		this.glassyChrome = true;
		return this;
	}

	OffsetEditBox withCompactChrome() {
		this.compactChrome = true;
		return this;
	}

	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		if (guiGraphics != null && this.glassyChrome) {
			int x = this.compactChrome ? this.getX() : this.getX() - 4;
			int y = this.compactChrome ? this.getY() : this.getY() - 2;
			int w = this.compactChrome ? this.getWidth() : this.getWidth() + 8;
			int h = this.compactChrome ? this.getHeight() : this.getHeight() + 4;
			guiGraphics.fill(x, y, x + w, y + h, this.isFocused() ? 0x70101010 : 0x58101010);
			guiGraphics.renderOutline(x, y, w, h, this.isFocused() ? -11756801 : 822083583);
		}
		int yOffset = this.compactChrome ? Math.max(0, (this.getHeight() - Minecraft.getInstance().font.lineHeight) / 2) + 1 : this.textYOffset;
		int xOffset = this.compactChrome ? 4 : 0;
		if (guiGraphics != null && (xOffset != 0 || yOffset != 0)) {
			guiGraphics.pose().pushMatrix();
			guiGraphics.pose().translate(xOffset, yOffset);
			super.renderWidget(guiGraphics, mouseX, mouseY, delta);
			guiGraphics.pose().popMatrix();
		} else {
			super.renderWidget(guiGraphics, mouseX, mouseY, delta);
		}
	}
}
