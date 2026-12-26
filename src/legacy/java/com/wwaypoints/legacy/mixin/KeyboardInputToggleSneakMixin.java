package com.wwaypoints.legacy.mixin;

import com.wwaypoints.WaypointsClient;
import net.minecraft.client.entity.living.player.KeyboardInput;
import net.minecraft.client.options.GameOptions;
import net.minecraft.client.options.KeyBinding;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 1.8.9 counterpart of KeyboardInputToggleSneakMixin: while toggle sneak is on, the sneak key reads as held at the
 * point the game reads it each tick (and, unless the player chose otherwise, not while a screen is open).
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputToggleSneakMixin {
	@Shadow @Final private GameOptions options;

	@Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/options/KeyBinding;isPressed()Z"))
	private boolean wwaypoints$readSneakInput(KeyBinding key) {
		boolean down = key.isPressed();
		if (down || key != options.sneakKey || !WaypointsClient.isToggleSneakEnabled()
			|| WaypointsClient.isToggleSneakInteractionSuppressed()) {
			return down;
		}
		if (!WaypointsClient.shouldToggleSneakStaySneakedInContainers() && net.minecraft.client.Minecraft.getInstance().screen != null) {
			return down;
		}
		return true;
	}
}
