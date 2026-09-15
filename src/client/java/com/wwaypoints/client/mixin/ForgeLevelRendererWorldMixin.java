//? if forge && (=1.21.3 || =1.21.5) {
/*package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wwaypoints.client.WaypointWorldRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Forge removed its world-stage event when Minecraft adopted the frame graph.
@Mixin(LevelRenderer.class)
public final class ForgeLevelRendererWorldMixin {
	@Inject(method = "renderSectionLayer", at = @At("TAIL"))
	private void wwaypoints$renderAfterTranslucent(
		RenderType renderType, double cameraX, double cameraY, double cameraZ,
		Matrix4f view, Matrix4f projection, CallbackInfo ci
	) {
		if (renderType != RenderType.translucent()) return;
		// The frame graph executes with the view matrix already in RenderSystem.
		WaypointWorldRenderer.renderNative(new PoseStack());
	}
}
*///?}