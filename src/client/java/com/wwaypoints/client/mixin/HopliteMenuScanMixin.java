package com.wwaypoints.client.mixin;

import com.wwaypoints.client.hoplite.HoplitePartyIntegration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class HopliteMenuScanMixin {
	@Inject(method = "handleSoundEvent", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$suppressFriendPageSound(ClientboundSoundPacket packet, CallbackInfo ci) {
		if (HoplitePartyIntegration.suppressScanSound()) ci.cancel();
	}
	@Inject(method = "handleSoundEntityEvent", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$suppressFriendEntityPageSound(ClientboundSoundEntityPacket packet, CallbackInfo ci) {
		if (HoplitePartyIntegration.suppressScanSound()) ci.cancel();
	}
	@Inject(method = "handleContainerContent", at = @At("TAIL"))
	private void wwaypoints$completeMenu(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
		//? if >=1.21.5 {
		/*HoplitePartyIntegration.menuContent(packet.containerId());
		*///?} else {
		HoplitePartyIntegration.menuContent(packet.getContainerId());
		//?}
	}
	@Inject(method = "handleOpenScreen", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$scanMenu(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
		// Vanilla reschedules packet handling onto this thread before we touch menu state.
		if (Minecraft.getInstance().isSameThread() && HoplitePartyIntegration.openMenu(packet)) ci.cancel();
	}
	@Inject(method = "handleContainerClose", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$closeScan(ClientboundContainerClosePacket packet, CallbackInfo ci) {
		if (Minecraft.getInstance().isSameThread() && HoplitePartyIntegration.closeMenu(packet.getContainerId())) ci.cancel();
	}
}
