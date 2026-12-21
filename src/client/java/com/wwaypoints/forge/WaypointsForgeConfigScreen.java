//? if forge {
/*package com.wwaypoints.forge;

import com.wwaypoints.client.screen.SettingsScreen;
import net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraft.client.gui.screens.Screen;

// Exposes the normal settings screen from Forge's native Mods list.
final class WaypointsForgeConfigScreen {
	private WaypointsForgeConfigScreen() {
	}

	// Forge 67.0.6 removed ModLoadingContext.get().
	//? if >=26.4 {
	/^static void register(ModLoadingContext context) {
	^///?} else {
	static void register() {
		ModLoadingContext context = ModLoadingContext.get();
	//?}
		context.registerExtensionPoint(ConfigScreenFactory.class,
			() -> new ConfigScreenFactory((minecraft, parent) -> create(parent)));
	}

	static Screen create(Screen parent) {
		return new SettingsScreen(parent);
	}
}
*///?}
