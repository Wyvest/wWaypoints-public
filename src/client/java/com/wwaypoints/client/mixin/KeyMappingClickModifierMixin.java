package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.wwaypoints.client.KeybindModifierGuard;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Records the modifier state at the instant of an in-game key press. Vanilla only counts the press,
 * so by the time a client tick drains the click the chord that produced it is gone. Release/reset
 * hooks delimit held toggle-sneak presses and keep the recorded queue aligned with vanilla.
 * This never cancels input, so other mods keep seeing it exactly as vanilla delivered it.
 */
@Mixin(KeyMapping.class)
public class KeyMappingClickModifierMixin {
	@Inject(method = "click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V", at = @At("HEAD"))
	private static void wwaypoints$recordPressModifiers(InputConstants.Key key, CallbackInfo ci) {
		KeybindModifierGuard.recordPress(key);
	}

	@Inject(method = "set(Lcom/mojang/blaze3d/platform/InputConstants$Key;Z)V", at = @At("HEAD"))
	private static void wwaypoints$recordRelease(InputConstants.Key key, boolean down, CallbackInfo ci) {
		if (!down) KeybindModifierGuard.recordRelease(key);
	}

	@Inject(method = "releaseAll", at = @At("HEAD"))
	private static void wwaypoints$clearPendingPresses(CallbackInfo ci) {
		// Vanilla clears its click queues on screen/focus changes; discard matching metadata too.
		KeybindModifierGuard.reset();
	}
}
