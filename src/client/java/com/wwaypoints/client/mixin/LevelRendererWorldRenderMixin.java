//? if =1.21.9 {
/*package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.framegraph.FramePass;
import com.wwaypoints.client.WaypointWorldRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Bridges the one release where Fabric had no public world-render event.
@Mixin(LevelRenderer.class)
public final class LevelRendererWorldRenderMixin {
	@Shadow private LevelTargetBundle targets;

	@Inject(method = "addLateDebugPass", at = @At("TAIL"))
	private void wwaypoints$addLateDebugPass(
		FrameGraphBuilder frameGraphBuilder,
		Vec3 cameraPosition,
		GpuBufferSlice fogBuffer,
		Frustum frustum,
		CallbackInfo ci
	) {
		FramePass pass = frameGraphBuilder.addPass("wwaypoints");
		targets.main = pass.readsAndWrites(targets.main);
		pass.executes(WaypointWorldRenderer::renderWorldPassImmediate);
	}
}
*///?}
