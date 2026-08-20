package com.wwaypoints.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class SettingsComposerDisabledLayerControls {
	private SettingsComposerDisabledLayerControls() {
	}

	static int add(
		int y,
		int rowH,
		int rowGap,
		int panelX,
		int panelW,
		String kindLabel,
		Runnable enableAction,
		Consumer<AbstractWidget> addWidget,
		Consumer<AbstractWidget> registerScrollWidget
	) {
		int x = panelX + 12;
		int w = Math.max(1, panelW - 24);
		int h = Math.max(72, rowH * 3 + 18);
		AbstractWidget notice = new com.wwaypoints.client.compat.CompatAbstractWidget(x, y, w, h, Component.empty()) {
			public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
				int bx = this.getX();
				int by = this.getY();
				int bw = this.getWidth();
				Font font = Minecraft.getInstance().font;
				String label = "Enable this layer to edit its properties.";
				int textY = by + 14;
				g.drawCenteredString(font, Component.literal(label), bx + bw / 2, textY, 0xFFB8C4D0);
			}

			protected void updateWidgetNarration(NarrationElementOutput out) {
			}
		};
		notice.active = false;
		addWidget.accept(notice);
		registerScrollWidget.accept(notice);
		UiButton enable = new UiButton(0, 0, 10, rowH, Component.literal("Enable " + kindLabel), enableAction, false, UiButton.Style.PRIMARY);
		int buttonW = Math.min(160, Math.max(96, w - 32));
		enable.setX(x + (w - buttonW) / 2);
		enable.setY(y + h - rowH - 12);
		enable.setWidth(buttonW);
		CompatWidget.setHeight(enable, rowH);
		addWidget.accept(enable);
		registerScrollWidget.accept(enable);
		return y + h + rowGap;
	}
}







