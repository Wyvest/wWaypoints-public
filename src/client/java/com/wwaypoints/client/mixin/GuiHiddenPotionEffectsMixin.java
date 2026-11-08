package com.wwaypoints.client.mixin;

import com.wwaypoints.WaypointsClient;
//? if <26.2
import net.minecraft.client.gui.Gui;
//? if >=26.2
//import net.minecraft.client.gui.Hud;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

//? if <26.2
@Mixin(Gui.class)
//? if >=26.2
//@Mixin(Hud.class)
public class GuiHiddenPotionEffectsMixin {
	@Redirect(
		//? if <26.1
		method = "renderEffects",
		//? if >=26.1
		//method = "extractEffects",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffectInstance;showIcon()Z")
	)
	private boolean wwaypoints$showHiddenEffectsOnHud(MobEffectInstance instance) {
		var config = WaypointsClient.getConfig();
		if (com.wwaypoints.client.ExtraFeatures.enabled(config)
			&& com.wwaypoints.client.ServerFeaturePolicy.allowsMod() && config.showHiddenPotionEffectsOnHud) {
			return true;
		}
		return instance.showIcon();
	}
}

