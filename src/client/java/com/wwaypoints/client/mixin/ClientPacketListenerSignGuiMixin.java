package com.wwaypoints.client.mixin;

import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundOpenSignEditorPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerSignGuiMixin {
	@Inject(method = "handleOpenSignEditor", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$disableSignEditorPopup(ClientboundOpenSignEditorPacket packet, CallbackInfo ci) {
		if (!wWaypointsClient.getConfig().signGuiPopup) {
			ci.cancel();
		}
	}
}

