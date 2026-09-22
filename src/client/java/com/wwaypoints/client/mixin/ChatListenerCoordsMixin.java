package com.wwaypoints.client.mixin;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.compat.ChatCompat;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatListener.class)
public class ChatListenerCoordsMixin {
	@Inject(method = "handleSystemMessage", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$hopliteSystemMessage(Component message, boolean systemMessageFlag, CallbackInfo ci) {
		if (ChatCompat.isServerSystemMessage(systemMessageFlag)
			&& com.wwaypoints.client.hoplite.HoplitePartyIntegration.systemMessage(message)) ci.cancel();
	}
	@ModifyVariable(method = "handleSystemMessage", at = @At("HEAD"), argsOnly = true)
	private Component wwaypoints$makeSystemCoordsClickable(Component message) {
		com.wwaypoints.client.diagnostics.HopliteCapture.chat(message);
		return WaypointsClient.withClickableCoords(message);
	}

	@ModifyVariable(method = "handleDisguisedChatMessage", at = @At("HEAD"), argsOnly = true)
	private Component wwaypoints$makeDisguisedCoordsClickable(Component message) {
		com.wwaypoints.client.diagnostics.HopliteCapture.chat(message);
		return WaypointsClient.withClickableCoords(message);
	}

	@ModifyVariable(method = "handlePlayerChatMessage", at = @At(value = "STORE"), ordinal = 0)
	private Component wwaypoints$makePlayerCoordsClickable(Component message) {
		com.wwaypoints.client.diagnostics.HopliteCapture.chat(message);
		return WaypointsClient.withClickableCoords(message);
	}
}

