package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;

final class SettingsComposerFocusController {
	private SettingsComposerFocusController() {
	}

	static boolean unfocusActiveFieldIfClickOutside(SettingsScreen screen, double mouseX, double mouseY) {
		GuiEventListener focused = screen.focusedWidget();
		if (!(focused instanceof AbstractWidget widget) || !WidgetVisibility.get(widget) || !widget.active) {
			return false;
		}
		boolean textField = widget instanceof EditBox;
		boolean inlineSlider = widget instanceof PercentSlider
			|| widget instanceof RangedFloatSlider
			|| widget instanceof RangedIntSlider
			|| widget instanceof UiRangeSlider;
		if (!textField && !inlineSlider) {
			return false;
		}
		boolean inside = SettingsComposerPanelGeometry.contains(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), mouseX, mouseY);
		if (inside) {
			return false;
		}
		widget.setFocused(false);
		screen.focusSettingsWidget(null);
		return false;
	}

	static void unfocusActiveInlineSliderIfClickOutside(SettingsScreen screen, double mouseX, double mouseY) {
		GuiEventListener focused = screen.focusedWidget();
		if (!(focused instanceof AbstractWidget widget) || !WidgetVisibility.get(widget) || !widget.active) {
			return;
		}
		boolean inlineSlider = widget instanceof PercentSlider
			|| widget instanceof RangedFloatSlider
			|| widget instanceof RangedIntSlider
			|| widget instanceof DefaultPercentSlider
			|| widget instanceof DefaultRangedFloatSlider
			|| widget instanceof UiRangeSlider;
		if (!inlineSlider) {
			return;
		}
		boolean inside = SettingsComposerPanelGeometry.contains(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), mouseX, mouseY);
		if (!inside) {
			widget.setFocused(false);
			screen.focusSettingsWidget(null);
		}
	}
}







