package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.components.EditBox;

final class WaypointListTextInputFocus {
	private WaypointListTextInputFocus() {
	}

	static void clear(EditBox... fields) {
		if (fields == null) {
			return;
		}
		for (EditBox field : fields) {
			if (field != null) {
				field.setFocused(false);
			}
		}
	}

	static boolean anyFocused(EditBox... fields) {
		if (fields == null) {
			return false;
		}
		for (EditBox field : fields) {
			if (field != null && WidgetVisibility.get(field) && field.isFocused()) {
				return true;
			}
		}
		return false;
	}
}







