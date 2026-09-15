//? if forge && >=26.1 {
/*package com.wwaypoints.forge;

//? if <26.2 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.wwaypoints.client.WaypointWorldRenderer;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.framegraph.FramePass;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelTargetBundle;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.LevelRenderState;
//?} else {
//import net.minecraft.client.renderer.state.LevelRenderState;
//?}
import net.minecraftforge.client.FramePassManager;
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
			new FramePassManager.PassDefinition() {
				@Override
				public void extracts(LevelTargetBundle bundle, FramePass pass) {
					// Declare the output so the frame graph retains and orders this pass.
					bundle.main = pass.readsAndWrites(bundle.main);
				}

				// Forge 62/63 invoke the two-argument callback; 61/64 also expose this one.
				// Keep both because Forge 61's default does not delegate to the older callback.
				public void extracts(LevelTargetBundle bundle, FramePass pass, DeltaTracker deltaTracker) {
					extracts(bundle, pass);
				}

				@Override
				public void executes(LevelRenderState state) {
					WaypointWorldRenderer.renderNative(new PoseStack());
				}
			}
		);
	}
	^///?}
}
*///?}
