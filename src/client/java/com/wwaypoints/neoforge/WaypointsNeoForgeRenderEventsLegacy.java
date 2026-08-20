//? if neoforge && <1.21.6 {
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

	private static void renderLevel(RenderLevelStageEvent event) {
		if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
			WaypointWorldRenderer.renderNeoForge(event.getPoseStack());
		}
	}
}
*///?}
