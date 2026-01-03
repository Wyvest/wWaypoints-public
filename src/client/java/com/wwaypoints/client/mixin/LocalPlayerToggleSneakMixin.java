package com.wwaypoints.client.mixin;

import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class LocalPlayerToggleSneakMixin {
	@Inject(method = "isShiftKeyDown", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$forceShiftWhileToggleSneakEnabled(CallbackInfoReturnable<Boolean> cir) {
		if (wWaypointsClient.isToggleSneakEnabled()) {
			if (!wWaypointsClient.areToggleSneakImprovementsEnabled()) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null && mc.screen != null) {
					return;
				}
			}
			if (wWaypointsClient.isToggleSneakInteractionSuppressed()) {
				return;
			}
			cir.setReturnValue(true);
		}
	}
}
