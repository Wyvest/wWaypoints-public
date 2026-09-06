package com.wwaypoints.client.mixin;

import com.wwaypoints.client.diagnostics.HopliteCapture;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
//? if >=1.20.5
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe transmitted commands, including GUI clicks and alternate command senders. */
@Mixin(Connection.class)
public class HopliteCaptureCommandsMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void wwaypoints$captureCommand(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof ServerboundChatCommandPacket command) {
            HopliteCapture.command(command.command());
            com.wwaypoints.client.hoplite.HoplitePartyIntegration.outgoingCommand(command.command());
        }
        //? if >=1.20.5 {
        if (packet instanceof ServerboundChatCommandSignedPacket command) {
            HopliteCapture.command(command.command());
            com.wwaypoints.client.hoplite.HoplitePartyIntegration.outgoingCommand(command.command());
        }
        //?}
    }
}
