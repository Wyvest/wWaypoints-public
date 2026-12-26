package com.wwaypoints.legacy.mixin;

import com.wwaypoints.client.NickHider;
import com.wwaypoints.client.skin.PlayerSkinPreview;
import net.minecraft.client.network.PlayerInfo;
import net.minecraft.resource.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 1.8.9 counterpart of NickHiderPlayerInfoMixin: your own listing shows your account's skin, cape and model. */
@Mixin(PlayerInfo.class)
public abstract class NickHiderPlayerInfoMixin {
	@Inject(method = "getSkinTexture", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$accountSkin(CallbackInfoReturnable<Identifier> cir) {
		PlayerInfo real = account();
		if (real == null) return;
		var user = com.wwaypoints.legacy.client.Minecraft.getInstance().getUser();
		var skin = real.getSkinTexture();
		var shown = PlayerSkinPreview.withBody(com.wwaypoints.legacy.resources.ResourceLocation.fromNamespaceAndPath(skin.getNamespace(), skin.getPath()),
			user.getName(), user.getProfileId(), real.getProfile());
		cir.setReturnValue(new Identifier(shown.getNamespace(), shown.getPath()));
	}

	@Inject(method = "getCapeTexture", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$accountCape(CallbackInfoReturnable<Identifier> cir) {
		PlayerInfo real = account();
		if (real != null) cir.setReturnValue(real.getCapeTexture());
	}

	@Inject(method = "getModelType", at = @At("HEAD"), cancellable = true)
	private void wwaypoints$accountModel(CallbackInfoReturnable<String> cir) {
		PlayerInfo real = account();
		if (real != null) cir.setReturnValue(PlayerSkinPreview.modelName(real.getProfile(), real.getModelType()));
	}

	/** The account's own listing to show instead of this one, or null; never this listing itself. */
	private PlayerInfo account() {
		PlayerInfo self = (PlayerInfo) (Object) this;
		var replacement = NickHider.replacement(com.wwaypoints.legacy.client.PlayerInfo.of(self));
		PlayerInfo real = replacement == null ? null : replacement.unwrap();
		return real == self ? null : real;
	}
}
