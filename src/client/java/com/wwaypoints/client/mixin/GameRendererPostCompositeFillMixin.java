//? if >=1.21.6 {
/*package com.wwaypoints.client.mixin;

import com.wwaypoints.client.WaypointWorldRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererPostCompositeFillMixin {
	@Inject(
		method = "renderLevel",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"
		)
	)
	private void wwaypoints$renderPostCompositeFill(
		DeltaTracker deltaTracker,
		CallbackInfo ci
	) {
		WaypointWorldRenderer.renderAfterShaderComposite();
	}
}
*///?}
