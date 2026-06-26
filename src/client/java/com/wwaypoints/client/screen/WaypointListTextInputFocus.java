package com.wwaypoints.client.screen;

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
			if (field != null && field.visible && field.isFocused()) {
				return true;
			}
		}
		return false;
	}
}







