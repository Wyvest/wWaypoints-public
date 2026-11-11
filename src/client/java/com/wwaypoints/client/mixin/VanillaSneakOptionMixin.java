package com.wwaypoints.client.mixin;

import com.wwaypoints.client.compat.ClientScreenCompat;
import com.wwaypoints.client.screen.SettingsScreen;
//? if <26.2
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replaces the native sneak-mode editor everywhere vanilla creates an option control. */
@Mixin(OptionInstance.class)
public abstract class VanillaSneakOptionMixin {
    // Vanilla changed this parameter from a Consumer to OptionInstance.ValueUpdateListener in
    // 26.2, so the descriptor below has to follow it. A target that does not exist is not a
    // compile error -- it is a string -- so it fails when Mixin applies, at launch.
    //? if <26.2 {
    @Inject(method = "createButton(Lnet/minecraft/client/Options;IIILjava/util/function/Consumer;)Lnet/minecraft/client/gui/components/AbstractWidget;",
        at = @At("HEAD"), cancellable = true)
    private void wwaypoints$openSneakSettings(Options options, int x, int y, int width,
        Consumer<?> onChange, CallbackInfoReturnable<AbstractWidget> callback) {
    //?} else {
    /*@Inject(method = "createButton(Lnet/minecraft/client/Options;IIILnet/minecraft/client/OptionInstance$ValueUpdateListener;)Lnet/minecraft/client/gui/components/AbstractWidget;",
        at = @At("HEAD"), cancellable = true)
    private void wwaypoints$openSneakSettings(Options options, int x, int y, int width,
        OptionInstance.ValueUpdateListener<?> onChange, CallbackInfoReturnable<AbstractWidget> callback) {
    *///?}
        if ((Object)this != options.toggleCrouch()
            || !com.wwaypoints.client.ExtraFeatures.enabled(com.wwaypoints.WaypointsClient.getConfig())
            || !com.wwaypoints.client.ServerFeaturePolicy.allowsMod()) return;
        callback.setReturnValue(Button.builder(Component.translatable("options.generic_value",
            Component.translatable("key.sneak"), Component.literal("wWaypoints")), button -> {
                Minecraft client = Minecraft.getInstance();
                client.setScreen(SettingsScreen.gameplayUtilities(ClientScreenCompat.screen(client)));
            }).bounds(x, y, width, 20).build());
    }
}
