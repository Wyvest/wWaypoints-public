package com.wwaypoints.legacy.mixin;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ServerFeaturePolicy;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.OpenSignEditorS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.8.9 counterpart of ClientPacketListenerSignGuiMixin: the "Disable Sign GUI Popup" extra. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class SignEditorMixin {
	@Inject(method = "handleOpenSignEditor", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$disableSignEditorPopup(OpenSignEditorS2CPacket packet, CallbackInfo ci) {
		if (ServerFeaturePolicy.suppressesSignEditor(WaypointsClient.getConfig())) ci.cancel();
	}
}
