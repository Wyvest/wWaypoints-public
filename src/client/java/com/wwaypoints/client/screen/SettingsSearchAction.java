package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
enum SettingsSearchAction {
	JUMP,
	OPEN_PAGE,
	OPEN_LABEL_STYLIST,
	OPEN_TOGGLE_SNEAK_OPTIONS,
	OPEN_IMPORT_EXPORT
}
