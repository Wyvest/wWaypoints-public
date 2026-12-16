package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class WaypointListNamePlaceholderRenderer {
	private WaypointListNamePlaceholderRenderer() {
	}

	static void render(GuiGraphics guiGraphics, Font font, EditBox nameField, boolean mixedNames, int color) {
		if (guiGraphics == null || font == null || nameField == null || !WidgetVisibility.get(nameField)) {
			return;
		}
		if (nameField.isFocused()) {
			return;
		}
		String v = nameField.getValue();
		if (v != null && !v.isBlank()) {
			return;
		}
		String placeholder = mixedNames ? "Multiple names" : "Name";
		int innerX = nameField.getX() + (CompatEditBox.isBordered(nameField) ? 4 : 0);
		int x = innerX;
		int y = CompatEditBox.isBordered(nameField) ? nameField.getY() + (nameField.getHeight() - 8) / 2 : nameField.getY();
		guiGraphics.drawString(font, Component.literal(placeholder), x, y, color, false);
	}
}







