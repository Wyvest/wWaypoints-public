//? if neoforge {
/*package com.wwaypoints.neoforge;

import com.wwaypoints.client.screen.SettingsScreen;
import net.neoforged.fml.ModLoadingContext;
//? if <1.20.5
import net.neoforged.neoforge.client.ConfigScreenHandler.ConfigScreenFactory;
//? if >=1.20.5
//import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.minecraft.client.gui.screens.Screen;

// Exposes the normal settings screen from NeoForge's native Mods list.
final class WaypointsNeoForgeConfigScreen {
	private WaypointsNeoForgeConfigScreen() {
	}

	static void register() {
		//? if <1.20.5 {
		ModLoadingContext.get().registerExtensionPoint(ConfigScreenFactory.class,
			() -> new ConfigScreenFactory((minecraft, parent) -> create(parent)));
		//?} else {
		/^ModLoadingContext.get().registerExtensionPoint(IConfigScreenFactory.class,
			() -> (container, parent) -> create(parent));
		^///?}
	}

	static Screen create(Screen parent) {
		return new SettingsScreen(parent);
	}
}
*///?}
