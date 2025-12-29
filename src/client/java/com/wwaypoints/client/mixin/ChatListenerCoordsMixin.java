package com.wwaypoints.client.mixin;

import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatListener.class)
public class ChatListenerCoordsMixin {
	@ModifyVariable(method = "handleSystemMessage", at = @At("HEAD"), argsOnly = true)
	private Component wwaypoints$makeSystemCoordsClickable(Component message) {
		return wWaypointsClient.withClickableCoords(message);
	}

	@ModifyVariable(method = "handleDisguisedChatMessage", at = @At("HEAD"), argsOnly = true)
	private Component wwaypoints$makeDisguisedCoordsClickable(Component message) {
		return wWaypointsClient.withClickableCoords(message);
	}

	@ModifyVariable(method = "handlePlayerChatMessage", at = @At(value = "STORE"), ordinal = 0)
	private Component wwaypoints$makePlayerCoordsClickable(Component message) {
		return wWaypointsClient.withClickableCoords(message);
	}
}

