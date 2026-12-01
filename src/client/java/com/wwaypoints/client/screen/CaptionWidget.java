package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class CaptionWidget extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private String text;

	CaptionWidget(int x, int y, int width, int height, String text) {
		super(x, y, width, height, Component.empty());
		this.text = text != null ? text : "";
		active = false;
	}

	void setText(String text) {
		this.text = text != null ? text : "";
	}

	@Override
	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		if (guiGraphics == null || text.isBlank()) {
			return;
		}
		guiGraphics.drawString(Minecraft.getInstance().font, Component.literal(text), getX(), getY(), UiTheme.textSubtle(), false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
	}
}
