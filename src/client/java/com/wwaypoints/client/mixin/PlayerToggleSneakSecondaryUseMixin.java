package com.wwaypoints.client.mixin;

import com.wwaypoints.wWaypointsClient;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerToggleSneakSecondaryUseMixin {
	@Inject(method = "isSecondaryUseActive", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$unsneakForImprovedToggleSneakInteractions(CallbackInfoReturnable<Boolean> cir) {
		if (!wWaypointsClient.areToggleSneakImprovementsEnabled() || !wWaypointsClient.isToggleSneakEnabled()) {
			return;
		}
		if (!wWaypointsClient.isToggleSneakInteractionSuppressed()) {
			return;
		}
		cir.setReturnValue(false);
	}
}
