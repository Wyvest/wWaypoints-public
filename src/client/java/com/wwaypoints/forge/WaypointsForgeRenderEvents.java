//? if forge && <1.21.3 {
/*package com.wwaypoints.forge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wwaypoints.client.WaypointWorldRenderer;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;

final class WaypointsForgeRenderEvents {
	private WaypointsForgeRenderEvents() {
	}

	static void register() {
		MinecraftForge.EVENT_BUS.addListener(WaypointsForgeRenderEvents::renderLevel);
	}

	private static void renderLevel(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
		//? if <1.20.5 {
		/^WaypointWorldRenderer.renderNative(event.getPoseStack());
		^///?} else {
		// LevelRenderer already applies its view matrix to RenderSystem before translucent blocks.
		// Applying the event matrix again rotates camera-relative highlights twice.
		WaypointWorldRenderer.renderNative(new PoseStack());
		//?}
	}
}
*///?}
