//? if =26.2 {
/*package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.wwaypoints.client.WaypointLateWorldRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Inserts the overlay after world composition, before vanilla can clear world depth for gizmos.
@Mixin(LevelRenderer.class)
public abstract class LevelRendererLateWaypointMixin {
	@Shadow @Final private LevelTargetBundle targets;

	@Inject(method = "render", at = @At("HEAD"))
	private void wwaypoints$beginHighlightFrame(CallbackInfo ci) {
		WaypointLateWorldRenderer.beginFrame();
	}

	@Inject(method = "addAlwaysOnTopPass", at = @At("HEAD"))
	private void wwaypoints$addLateHighlights(FrameGraphBuilder graph,
		FeatureRenderDispatcher.PreparedFrame preparedFrame, GpuBufferSlice fog, CallbackInfo ci) {
		WaypointLateWorldRenderer.addPass(graph, targets, fog);
	}

	@Inject(method = "close", at = @At("TAIL"))
	private void wwaypoints$closeHighlightBuffers(CallbackInfo ci) {
		WaypointLateWorldRenderer.close();
	}
}
*///?}
