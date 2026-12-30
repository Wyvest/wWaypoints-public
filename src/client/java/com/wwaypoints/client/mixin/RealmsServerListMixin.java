//? if >=26.2 {
/*package com.wwaypoints.client.mixin;

import com.mojang.realmsclient.dto.GuardedSerializer;
import com.mojang.realmsclient.dto.RealmsServerList;
import com.wwaypoints.client.RealmConnectionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Tells whether the player has two Realms with the same name.
@Mixin(RealmsServerList.class)
public class RealmsServerListMixin {
	@Inject(method = "parse", at = @At("RETURN"))
	private static void wwaypoints$rememberRealms(GuardedSerializer gson, String json, CallbackInfoReturnable<RealmsServerList> cir) {
		RealmsServerList list = cir.getReturnValue();
		if (list != null) RealmConnectionContext.rememberRealms(list.servers());
	}
}
*///?}
