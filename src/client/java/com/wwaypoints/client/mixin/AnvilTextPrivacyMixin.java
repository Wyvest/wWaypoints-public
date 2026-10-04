package com.wwaypoints.client.mixin;

import com.wwaypoints.client.SignTextPrivacy;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.network.chat.Component;
//? if !(forge && <1.21.11) {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//?} else
//import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AnvilScreen.class)
public class AnvilTextPrivacyMixin {
	// Prefilling the name invokes the rename responder without a player typing.
	// Keep its comparison against the original item name consistent with that prefill.
	//? if !(forge && <1.21.11) {
	@WrapOperation(method = {"slotChanged", "onNameChanged"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/network/chat/Component;getString()Ljava/lang/String;"))
	private String wwaypoints$protectItemName(Component component, Operation<String> original) {
		return original.call(SignTextPrivacy.sanitize(component));
	}
	//?} else {
	/*@Redirect(method = {"slotChanged", "onNameChanged"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/network/chat/Component;getString()Ljava/lang/String;"))
	private String wwaypoints$protectItemName(Component component) {
		return SignTextPrivacy.sanitize(component).getString();
	}
	*///?}
}
