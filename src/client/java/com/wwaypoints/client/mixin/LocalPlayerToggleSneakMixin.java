package com.wwaypoints.client.mixin;

import com.wwaypoints.WaypointsClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class LocalPlayerToggleSneakMixin {
	@Inject(method = "isShiftKeyDown", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$forceShiftWhileToggleSneakEnabled(CallbackInfoReturnable<Boolean> cir) {
		if (WaypointsClient.isToggleSneakEnabled()) {
			if (!WaypointsClient.shouldToggleSneakStaySneakedInContainers()) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null && mc.screen != null) {
					return;
				}
			}
			if (WaypointsClient.isToggleSneakInteractionSuppressed()) {
				return;
			}
			cir.setReturnValue(true);
		}
	}

	@WrapOperation(
		method = "canStartSprinting",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/player/LocalPlayer;isMovingSlowly()Z"
		)
	)
	private boolean wwaypoints$allowSneakSprintStart(LocalPlayer player, Operation<Boolean> original) {
		if (wwaypoints$betterSneakSprintingKeyDown(player)) {
			return false;
		}
		return original.call(player);
	}

	@WrapOperation(
		method = "shouldStopRunSprinting",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/player/ClientInput;hasForwardImpulse()Z"
		)
	)
	private boolean wwaypoints$keepSneakSprintWhenMovementStops(ClientInput input, Operation<Boolean> original) {
		LocalPlayer player = (LocalPlayer) (Object) this;
		if (wwaypoints$betterSneakSprintingKeyDown(player)) {
			return true;
		}
		return original.call(input);
	}

	private boolean wwaypoints$betterSneakSprintingKeyDown(LocalPlayer player) {
		Minecraft mc = Minecraft.getInstance();
		return WaypointsClient.isBetterSneakSprintingEnabled()
			&& WaypointsClient.isToggleSneakEnabled()
			&& player != null
			&& player.isShiftKeyDown()
			&& player.input != null
			&& player.input.keyPresses != null
			&& !player.input.keyPresses.backward()
			&& mc != null
			&& mc.options != null
			&& mc.options.keySprint != null
			&& mc.options.keySprint.isDown();
	}
}
