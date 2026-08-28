//? if forge && >=1.21.11 {
/*package com.wwaypoints.forge;

//? if <26.2 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.wwaypoints.client.WaypointWorldRenderer;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.event.AddFramePassEvent;
//?}

final class WaypointsForgeRenderEvents {
	private static boolean registered;

	private WaypointsForgeRenderEvents() {
	}

	static synchronized void register() {
		if (registered) return;
		registered = true;
		// Forge 26.2 does not expose the SubmitNodeCollector from its frame-pass event;
		// ForgeLevelRendererSubmitMixin bridges that one rendering API gap.
		//? if <26.2
		AddFramePassEvent.BUS.addListener(WaypointsForgeRenderEvents::addWaypointPass);
	}

	//? if <26.2 {
	/^private static void addWaypointPass(AddFramePassEvent event) {
		event.addPass(
			Identifier.fromNamespaceAndPath("wwaypoints", "world_waypoints"),
			state -> WaypointWorldRenderer.renderNative(new PoseStack())
		);
	}
	^///?}
}
*///?}
