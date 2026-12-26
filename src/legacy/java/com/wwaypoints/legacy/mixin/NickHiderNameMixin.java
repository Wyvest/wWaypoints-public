package com.wwaypoints.legacy.mixin;

import com.wwaypoints.client.NickHider;
import net.minecraft.entity.living.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 1.8.9 counterpart of NickHiderPlayerNameMixin: your own rendered name is your account name; team formatting stays. */
@Mixin(PlayerEntity.class)
public abstract class NickHiderNameMixin {
	@Redirect(method = "getDisplayName", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/entity/living/player/PlayerEntity;getName()Ljava/lang/String;", ordinal = 0))
	private String wwaypoints$accountName(PlayerEntity player) {
		return player == net.minecraft.client.Minecraft.getInstance().player && NickHider.enabled()
			? NickHider.name().getString() : player.getName();
	}
}
