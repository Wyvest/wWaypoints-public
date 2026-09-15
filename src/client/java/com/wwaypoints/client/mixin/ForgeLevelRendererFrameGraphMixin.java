//? if forge && (>=1.21.6 && <=1.21.7) {
/*package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.wwaypoints.client.WaypointWorldRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Bridges Forge versions which temporarily omitted the public frame-pass event.
@Mixin(LevelRenderer.class)
public final class ForgeLevelRendererFrameGraphMixin {
	@Shadow private LevelTargetBundle targets;

	@Inject(method = "addLateDebugPass", at = @At("TAIL"))
	private void wwaypoints$addWorldPass(
		FrameGraphBuilder graph, Vec3 cameraPosition, GpuBufferSlice fog, CallbackInfo ci
	) {
		var pass = graph.addPass("wwaypoints");
		targets.main = pass.readsAndWrites(targets.main);
		pass.executes(() -> WaypointWorldRenderer.renderNative(new PoseStack()));
	}
}
*///?}