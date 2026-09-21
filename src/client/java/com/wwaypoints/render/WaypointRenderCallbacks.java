package com.wwaypoints.render;

import com.wwaypoints.client.WaypointWorldRenderer;
//? if >=1.21.10 && fabric {
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
//?}
//? if fabric && <1.21.9
//import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

/** Registers the version-specific world-render lifecycle callbacks. */
public final class WaypointRenderCallbacks {
	private WaypointRenderCallbacks() { }

	public static void register(com.wwaypoints.client.WaypointManager waypointManager, java.util.function.Supplier<com.wwaypoints.client.ModConfig> config) {
		WaypointWorldRenderer.register(waypointManager, config);
		// 26.2+ prepares submitted geometry before drawing; late submissions slip into the next frame.
		//? if fabric && <1.21.9 {
		/*WorldRenderEvents.LAST.register(WaypointWorldRenderer::renderLegacyFabric);
		WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, hitResult) -> WaypointWorldRenderer.shouldRenderVanillaBlockOutline());
		*///?} else if >=26.2 && fabric {
		/*WorldRenderEvents.COLLECT_SUBMITS.register(WaypointWorldRenderer::renderAfterEntities);
		WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outlineRenderState) -> WaypointWorldRenderer.shouldRenderVanillaBlockOutline());
		*///?} else if >=26.1 && fabric {
		/*WorldRenderEvents.AFTER_TRANSLUCENT_FEATURES.register(WaypointWorldRenderer::renderAfterEntities);
		WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outlineRenderState) -> WaypointWorldRenderer.shouldRenderVanillaBlockOutline());
		*///?} else if >=1.21.10 && fabric {
		WorldRenderEvents.END_MAIN.register(WaypointWorldRenderer::renderEndMainTransparentImmediate);
		WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outlineRenderState) -> WaypointWorldRenderer.shouldRenderVanillaBlockOutline());
		//?}
	}

}
