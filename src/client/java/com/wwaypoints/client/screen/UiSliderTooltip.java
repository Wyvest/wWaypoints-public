package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class UiSliderTooltip {
	private static final Component RIGHT_CLICK_HINT = Component.literal("Right click to set value.");

	private UiSliderTooltip() {
	}

	static boolean isSliderWidget(AbstractWidget widget) {
		return widget instanceof AbstractSliderButton || widget instanceof UiRangeSlider;
	}

	static void setHintTooltipForNextFrame(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, RIGHT_CLICK_HINT, mouseX, mouseY);
	}
}
