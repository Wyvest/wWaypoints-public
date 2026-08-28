package com.wwaypoints.client.compat;

import net.minecraft.client.gui.components.EditBox;

import java.util.function.Predicate;

/** Optional EditBox presentation features added by newer Minecraft releases. */
public final class EditBoxCompat {
	private EditBoxCompat() {
	}

	public static void setCentered(EditBox editBox, boolean centered) {
		if (editBox == null) return;
		//? if >=1.21.6 {
		/*editBox.setCentered(centered);
		*///?}
	}

	public static void setFilter(EditBox editBox, Predicate<String> filter) {
		if (editBox == null || filter == null) return;
		//? if <26.1 {
		editBox.setFilter(filter);
		//?} else {
		/*String[] lastAccepted = {editBox.getValue()};
		editBox.setResponder(value -> {
			if (filter.test(value)) {
				lastAccepted[0] = value;
			} else {
				editBox.setValue(lastAccepted[0] != null ? lastAccepted[0] : "");
			}
		});
		*///?}
	}
}
