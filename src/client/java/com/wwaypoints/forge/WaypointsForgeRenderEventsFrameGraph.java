//? if forge && =1.21.4 {
/*package com.wwaypoints.forge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wwaypoints.client.WaypointWorldRenderer;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.event.AddFramePassEvent;
import net.minecraftforge.common.MinecraftForge;

final class WaypointsForgeRenderEvents {
	private WaypointsForgeRenderEvents() {
	}

	static void register() {
		MinecraftForge.EVENT_BUS.addListener(WaypointsForgeRenderEvents::addWaypointPass);
	}

	private static void addWaypointPass(AddFramePassEvent event) {
		var pass = event.createPass(Identifier.fromNamespaceAndPath("wwaypoints", "world_waypoints"));
		var targets = event.getBundle();
		// Retain the pass and order it after the world's main color/depth output.
		targets.main = pass.readsAndWrites(targets.main);
		pass.executes(() -> WaypointWorldRenderer.renderNative(new PoseStack()));
	}
}
*///?}