package com.wwaypoints.client.mixin;

import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.KeyboardInput;
//? if >=1.21.2 {
import net.minecraft.world.entity.player.Input;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputToggleSneakMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void wwaypoints$applyToggleSneakAfterVanillaInputTick(CallbackInfo ci) {
		if (!WaypointsClient.isToggleSneakEnabled()) {
			return;
		}
		if (WaypointsClient.isToggleSneakInteractionSuppressed()) {
			return;
		}
		if (!WaypointsClient.shouldToggleSneakStaySneakedInContainers()) {
			Minecraft mc = Minecraft.getInstance();
			if (mc != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(mc) != null) {
				return;
			}
		}
		//? if >=1.21.2 {
		ClientInputAccessor accessor = (ClientInputAccessor) this;
		Input keyPresses = accessor.wwaypoints$getKeyPresses();
		if (keyPresses == null || keyPresses.shift()) {
			return;
		}

		Input updated = new Input(
			keyPresses.forward(),
			keyPresses.backward(),
			keyPresses.left(),
			keyPresses.right(),
			keyPresses.jump(),
			true,
			keyPresses.sprint()
		);
		accessor.wwaypoints$setKeyPresses(updated);
		// Vanilla already calculated movement from the unchanged directional keys.
		//?} else {
		/*((net.minecraft.client.player.Input) (Object) this).shiftKeyDown = true;
		*///?}
	}
}
