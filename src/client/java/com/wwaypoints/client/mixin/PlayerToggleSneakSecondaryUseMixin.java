package com.wwaypoints.client.mixin;

import com.wwaypoints.WaypointsClient;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerToggleSneakSecondaryUseMixin {
	@Inject(method = "isSecondaryUseActive", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$unsneakForImprovedToggleSneakInteractions(CallbackInfoReturnable<Boolean> cir) {
		if (!WaypointsClient.areToggleSneakImprovementsEnabled() || !WaypointsClient.isToggleSneakEnabled()) {
			return;
		}
		if (!WaypointsClient.isToggleSneakInteractionSuppressed()) {
			return;
		}
		cir.setReturnValue(false);
	}
}
