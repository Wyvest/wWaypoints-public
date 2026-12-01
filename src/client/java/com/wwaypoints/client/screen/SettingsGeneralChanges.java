package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.BlockModelHighlightGeometry;
import net.minecraft.client.Minecraft;

final class SettingsGeneralChanges {
	private SettingsGeneralChanges() {}

	static void zoomWithFov(boolean enabled) {
		var config = WaypointsClient.getConfig();
		config.ignoreFov = enabled;
		Minecraft client = Minecraft.getInstance();
		if (enabled && client != null && client.options != null) {
			config.ignoreFovBaselineDeg = client.options.fov().get();
		}
		WaypointsClient.saveConfig();
	}

	static void deathWaypoints(boolean enabled) {
		var config = WaypointsClient.getConfig();
		boolean changed = config.deathWaypoints != enabled;
		config.deathWaypoints = enabled;
		WaypointsClient.saveConfig();
		if (changed) WaypointsClient.syncDeathWaypointsHiddenStateAfterToggle(enabled);
	}

	static void useBlockModel(boolean enabled) {
		var config = WaypointsClient.getConfig();
		if (config.useBlockModel == enabled) return;
		config.useBlockModel = enabled;
		BlockModelHighlightGeometry.clearLastAirShapeCache();
		WaypointsClient.saveConfig();
		WaypointsClient.saveWaypoints();
	}
}
