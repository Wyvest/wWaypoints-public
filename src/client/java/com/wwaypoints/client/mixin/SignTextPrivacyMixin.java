package com.wwaypoints.client.mixin;

import com.wwaypoints.client.SignTextPrivacy;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SignText.class)
public class SignTextPrivacyMixin {
	//? if >=26.3 {
	/*@Inject(method = "getMessages", at = @At("RETURN"), cancellable = true)
	private void wwaypoints$protectMessages(boolean filtered, CallbackInfoReturnable<java.util.List<Component>> cir) {
		java.util.List<Component> original = cir.getReturnValue();
		java.util.List<Component> messages = original;
		for (int i = 0; i < original.size(); i++) {
			Component sanitized = SignTextPrivacy.sanitize(original.get(i));
			if (sanitized != original.get(i)) {
				if (messages == original) messages = new java.util.ArrayList<>(original);
				messages.set(i, sanitized);
			}
		}
		if (messages != original) cir.setReturnValue(java.util.List.copyOf(messages));
	}
	*///?} else {
	// Editor constructors use either getter depending on Minecraft version. Cover both sides
	// and filtered text without changing the stored sign or depending on popup suppression.
	@Inject(method = "getMessage", at = @At("RETURN"), cancellable = true)
	private void wwaypoints$protectMessage(int line, boolean filtered, CallbackInfoReturnable<Component> cir) {
		cir.setReturnValue(SignTextPrivacy.sanitize(cir.getReturnValue()));
	}

	@Inject(method = "getMessages", at = @At("RETURN"), cancellable = true)
	private void wwaypoints$protectMessages(boolean filtered, CallbackInfoReturnable<Component[]> cir) {
		Component[] original = cir.getReturnValue();
		Component[] messages = original;
		for (int i = 0; i < messages.length; i++) {
			Component sanitized = SignTextPrivacy.sanitize(original[i]);
			if (sanitized != original[i]) {
				if (messages == original) messages = original.clone();
				messages[i] = sanitized;
			}
		}
		if (messages != original) cir.setReturnValue(messages);
	}
	//?}
}
