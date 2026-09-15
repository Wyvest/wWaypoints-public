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

	static void register() {
		ModLoadingContext.get().registerExtensionPoint(ConfigScreenFactory.class,
			() -> new ConfigScreenFactory((minecraft, parent) -> create(parent)));
	}

	static Screen create(Screen parent) {
		return new SettingsScreen(parent);
	}
}
*///?}
