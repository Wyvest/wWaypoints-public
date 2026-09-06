package com.wwaypoints.client.screen;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;

/** Clears text entry on outside clicks, including clicks that no widget consumes. */
public final class UiTextInputFocus {
	private UiTextInputFocus() {
	}

	public static void blurOutside(ContainerEventHandler screen, double mouseX, double mouseY) {
		if (screen == null) return;
		for (var child : screen.children()) {
			if (child instanceof EditBox field && blurOutside(field, mouseX, mouseY)
				&& screen.getFocused() == field) {
				screen.setFocused(null);
			}
		}
	}

	static boolean blurOutside(EditBox field, double mouseX, double mouseY) {
		if (field == null || !field.isFocused() || field.isMouseOver(mouseX, mouseY)) return false;
		field.setFocused(false);
		return true;
	}
}
