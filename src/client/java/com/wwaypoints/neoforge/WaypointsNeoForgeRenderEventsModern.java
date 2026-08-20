//? if neoforge && >=1.21.6 && <26.2 {
/*package com.wwaypoints.neoforge;

import com.wwaypoints.client.WaypointWorldRenderer;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

final class WaypointsNeoForgeRenderEvents {
	private WaypointsNeoForgeRenderEvents() {
	}

	static void register() {
		NeoForge.EVENT_BUS.addListener(WaypointsNeoForgeRenderEvents::renderLevel);
	}

	private static void renderLevel(RenderLevelStageEvent.AfterTranslucentBlocks event) {
		WaypointWorldRenderer.renderNeoForge(event.getPoseStack());
	}
}
*///?}
