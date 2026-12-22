//? if >=1.21 && <1.21.6 && fabric {
/*package com.wwaypoints.client.mixin;

import com.wwaypoints.client.compat.LegacyLateGui;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// PolyCompose injects at the same point with the default priority; a higher one runs after it.
@Mixin(value = Minecraft.class, priority = 1500)
abstract class MinecraftLateGuiMixin {
	//? if >=1.21.5 {
	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V"), require = 0)
	//?} else {
	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V"), require = 0)
	//?}
	private void wwaypoints$drawOverOneClientWindows(boolean tick, CallbackInfo ci) {
		LegacyLateGui.drawQueued();
	}
}
*///?}
