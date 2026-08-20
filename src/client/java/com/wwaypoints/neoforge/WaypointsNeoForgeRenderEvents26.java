//? if neoforge && >=26.2 {
/*package com.wwaypoints.neoforge;

import com.wwaypoints.client.WaypointWorldRenderer;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.common.NeoForge;

final class WaypointsNeoForgeRenderEvents {
	private WaypointsNeoForgeRenderEvents() {
	}

	static void register() {
		NeoForge.EVENT_BUS.addListener(WaypointsNeoForgeRenderEvents::submitGeometry);
	}

	private static void submitGeometry(SubmitCustomGeometryEvent event) {
		WaypointWorldRenderer.renderNeoForge(event.getPoseStack(), event.getSubmitNodeCollector());
	}
}
*///?}
