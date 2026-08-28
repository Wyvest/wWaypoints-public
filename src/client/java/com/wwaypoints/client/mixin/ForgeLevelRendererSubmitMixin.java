//? if forge && >=26.2 {
/*package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wwaypoints.client.WaypointWorldRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public final class ForgeLevelRendererSubmitMixin {
	@Inject(method = "submitBlockEntities", at = @At("TAIL"))
	private void wwaypoints$submitGeometry(
		PoseStack matrices,
		LevelRenderState levelRenderState,
		SubmitNodeCollector submit,
		CallbackInfo ci
	) {
		WaypointWorldRenderer.renderNative(matrices, submit);
	}
}
*///?}
