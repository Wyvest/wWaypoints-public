package com.wwaypoints.client.mixin;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ExtraKeybindVisibility;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
//? if >=1.21
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
//? if <1.21
//import net.minecraft.client.gui.screens.controls.KeyBindsList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(KeyBindsList.class)
public abstract class KeyBindsListExtrasMixin {
    @Redirect(method = "<init>", at = @At(value = "FIELD",
        target = "Lnet/minecraft/client/Options;keyMappings:[Lnet/minecraft/client/KeyMapping;"))
    private KeyMapping[] wwaypoints$visibleBindings(Options options) {
        // Filter before vanilla creates category headers, without unregistering keys or changing options.
        return ExtraKeybindVisibility.forControls(options.keyMappings, WaypointsClient.getConfig());
    }
}
