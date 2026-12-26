package com.wwaypoints.legacy.mixin;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ExtraKeybindVisibility;
import com.wwaypoints.legacy.input.KeyMapping;
import net.minecraft.client.gui.screen.menu.options.ControlsListWidget;
import net.minecraft.client.options.GameOptions;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.gui.widget.EntryListWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/** 1.8.9 counterpart of KeyBindsListExtrasMixin: Extras keys are left out of Controls while Extras are off. */
@Mixin(ControlsListWidget.class)
public abstract class ControlsExtrasMixin {
	@Shadow @Final @Mutable private EntryListWidget.Entry[] entries;

	@Redirect(method = "<init>", at = @At(value = "FIELD",
		target = "Lnet/minecraft/client/options/GameOptions;keyBindings:[Lnet/minecraft/client/options/KeyBinding;"))
	private KeyBinding[] wwaypoints$visibleBindings(GameOptions options) {
		KeyMapping[] mappings = Arrays.stream(options.keyBindings).map(KeyMapping::existing).toArray(KeyMapping[]::new);
		return Arrays.stream(ExtraKeybindVisibility.forControls(mappings, WaypointsClient.getConfig()))
			.map(KeyMapping::unwrap).toArray(KeyBinding[]::new);
	}

	/** 1.8.9 sizes the list for every category, so a category whose keys were all left out leaves empty rows. */
	@Inject(method = "<init>", at = @At("TAIL"))
	private void wwaypoints$dropEmptyRows(CallbackInfo ci) {
		if (Arrays.stream(entries).anyMatch(java.util.Objects::isNull)) {
			entries = Arrays.stream(entries).filter(java.util.Objects::nonNull).toArray(EntryListWidget.Entry[]::new);
		}
	}
}
