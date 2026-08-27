//? if forge && <1.21.11 {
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
		//? if <1.21 {
		/^WaypointWorldRenderer.renderNative(event.getPoseStack());
		^///?} else {
		PoseStack matrices = new PoseStack();
		matrices.mulPose(event.getPoseStack());
		WaypointWorldRenderer.renderNative(matrices);
		//?}
	}
}
*///?}
