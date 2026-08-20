package com.wwaypoints.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Accesses the active screen before and after it moved behind Gui in 26.2. */
public final class ClientScreenCompat {
	private ClientScreenCompat() {
	}

	public static Screen screen(Minecraft client) {
		if (client == null) return null;
		//? if >=26.2
		//return client.gui != null ? client.gui.screen() : null;
		//? if <26.2
		return client.screen;
	}
}
