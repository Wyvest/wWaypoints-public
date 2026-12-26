package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class UiSliderTooltip {
	private static final Component RIGHT_CLICK_HINT = Component.literal("Right click to set value.");

	private static final Component RANGE_HINT = Component.literal("Click a number to set its value.");

	private UiSliderTooltip() {
	}

	/** The hint text, for slider ports that draw their own tooltip. */
	static String hintText() {
		return RIGHT_CLICK_HINT.getString();
	}

	static boolean isSliderWidget(AbstractWidget widget) {
		return widget instanceof AbstractSliderButton || widget instanceof UiRangeSlider;
	}

	static Component hintFor(AbstractWidget widget) {
		return widget instanceof UiRangeSlider ? RANGE_HINT : RIGHT_CLICK_HINT;
	}

	static void setHintTooltipForNextFrame(GuiGraphics guiGraphics, AbstractWidget widget, int mouseX, int mouseY) {
		com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, hintFor(widget), mouseX, mouseY);
	}
}
