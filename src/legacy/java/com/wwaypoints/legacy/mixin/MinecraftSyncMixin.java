package com.wwaypoints.legacy.mixin;

import com.wwaypoints.legacy.client.LegacyClientEvents;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the Mojang-shaped {@code Minecraft} facade current and drives the client tick events on 1.8.9. */
@Mixin(Minecraft.class)
public abstract class MinecraftSyncMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void wwaypoints$startTick(CallbackInfo ci) {
		LegacyClientEvents.startTick();
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void wwaypoints$endTick(CallbackInfo ci) {
		LegacyClientEvents.endTick();
	}

	@Inject(method = "runGame", at = @At("HEAD"))
	private void wwaypoints$startFrame(CallbackInfo ci) {
		LegacyClientEvents.startFrame();
	}
}
