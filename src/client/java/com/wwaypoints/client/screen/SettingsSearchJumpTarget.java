package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
record SettingsSearchJumpTarget(SettingsScreen.Page page, String section, String label, int x, int y, int w, int h) {
}
