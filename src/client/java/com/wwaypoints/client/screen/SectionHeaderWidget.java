package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

final class SectionHeaderWidget extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final String title;

	SectionHeaderWidget(int x, int y, int width, int height, String title) {
		super(x, y, width, height, Component.empty());
		this.title = title != null ? title : "";
		active = false;
	}

	@Override
	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		UiStyle.drawSectionHeader(guiGraphics, getX(), getY(), getWidth(), getHeight(), "");
		if (title.isBlank()) {
			return;
		}
		var font = Minecraft.getInstance().font;
		int textY = UiRenderUtil.centeredTextY(getY(), getHeight(), font.lineHeight);
		guiGraphics.drawString(
			font,
			Component.literal(title).withStyle(Style.EMPTY.withBold(true)),
			getX() + 10,
			textY,
			UiTheme.TEXT,
			false
		);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
	}
}
