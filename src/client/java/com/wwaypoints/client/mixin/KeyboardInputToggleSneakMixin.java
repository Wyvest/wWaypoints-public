package com.wwaypoints.client.mixin;

import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(KeyboardInput.class)
public class KeyboardInputToggleSneakMixin {
	@Redirect(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z")
	)
	private boolean wwaypoints$forceShiftDownForToggleSneak(KeyMapping mapping) {
		if (wWaypointsClient.isToggleSneakEnabled() && "key.sneak".equals(mapping.getName())) {
			if (wWaypointsClient.isToggleSneakInteractionSuppressed()) {
				return mapping.isDown();
			}
			if (!wWaypointsClient.areToggleSneakImprovementsEnabled()) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null && mc.screen != null) {
					return mapping.isDown();
				}
			}
			return true;
		}
		return mapping.isDown();
	}
}
