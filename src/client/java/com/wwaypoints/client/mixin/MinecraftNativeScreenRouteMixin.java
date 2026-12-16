package com.wwaypoints.client.mixin;

import com.wwaypoints.client.screen.NativeScreenRoutes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Opens the OneClient-native window in place of a classic wWaypoints screen when one exists. */
@Mixin(Minecraft.class)
abstract class MinecraftNativeScreenRouteMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true, require = 0)
	private Screen wwaypoints$routeNativeScreen(Screen screen) {
		return NativeScreenRoutes.route(screen);
	}
}
