package com.wwaypoints.legacy.mixin;

import com.wwaypoints.legacy.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fires the client-stopping event as 1.8.9 shuts down, so wWaypoints can save. */
@Mixin(net.minecraft.client.Minecraft.class)
public abstract class MinecraftStopMixin {
	@Inject(method = "shutdown", at = @At("HEAD"))
	private void wwaypoints$stopping(CallbackInfo ci) {
		ClientLifecycleEvents.fireStopping();
	}
}
