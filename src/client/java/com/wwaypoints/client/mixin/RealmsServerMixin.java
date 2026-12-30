//? if >=26.2 {
/*package com.wwaypoints.client.mixin;

import com.mojang.realmsclient.dto.RealmsServer;
import com.wwaypoints.client.RealmConnectionContext;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Every way of joining a Realm creates its server entry here, which then only keeps the name.
@Mixin(RealmsServer.class)
public class RealmsServerMixin {
	@Inject(method = "toServerData", at = @At("RETURN"))
	private void wwaypoints$rememberConnection(String address, CallbackInfoReturnable<ServerData> cir) {
		RealmConnectionContext.rememberConnection((RealmsServer) (Object) this, cir.getReturnValue());
	}
}
*///?}
