package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
record SettingsSearchEntry(
	SettingsScreen.Page page,
	String section,
	String label,
	String description,
	int ordinal,
	SettingsSearchAction action,
	String keywords
) {
	SettingsSearchEntry(SettingsScreen.Page page, String section, String label, String description, int ordinal) {
		this(page, section, label, description, ordinal, SettingsSearchAction.JUMP, "");
	}

	SettingsSearchEntry {
		action = action != null ? action : SettingsSearchAction.JUMP;
		keywords = keywords != null ? keywords : "";
	}
}
