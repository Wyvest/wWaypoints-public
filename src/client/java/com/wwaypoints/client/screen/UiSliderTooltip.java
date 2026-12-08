package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

final class UiSliderTooltip {
	private static final Component RIGHT_CLICK_HINT = Component.literal("Right click to set value.");

	private UiSliderTooltip() {
	}

	/** The hint text, for slider ports that draw their own tooltip. */
	static String hintText() {
		return RIGHT_CLICK_HINT.getString();
	}

	static boolean isSliderWidget(AbstractWidget widget) {
		return widget instanceof AbstractSliderButton || widget instanceof UiRangeSlider;
	}

	static List<Component> withHint(List<Component> existing) {
		if (existing == null || existing.isEmpty()) {
			return List.of(RIGHT_CLICK_HINT);
		}
		for (Component c : existing) {
			if (c == null) continue;
			if (RIGHT_CLICK_HINT.getString().equals(c.getString())) {
				return existing;
			}
		}
		ArrayList<Component> out = new ArrayList<>(existing.size() + 1);
		out.addAll(existing);
		out.add(RIGHT_CLICK_HINT);
		return out;
	}

	static void setHintTooltipForNextFrame(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, RIGHT_CLICK_HINT, mouseX, mouseY);
	}
}
