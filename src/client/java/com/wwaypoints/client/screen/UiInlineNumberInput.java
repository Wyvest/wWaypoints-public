package com.wwaypoints.client.screen;

import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

/** Gives an open numeric field first use of keys that also navigate its parent screen. */
interface UiInlineNumberInput {
	boolean isEditingValue();
	boolean keyPressed(KeyEvent event);

	/** Saves a typed value now, before its waypoint can stop being the selected one. */
	static void finishFocused(ContainerEventHandler screen) {
		if (screen.getFocused() instanceof UiInlineNumberInput input && input.isEditingValue()) screen.setFocused(null);
	}

	static boolean handleFocusedKey(Screen screen, KeyEvent event) {
		if (event == null || !(screen.getFocused() instanceof UiInlineNumberInput input) || !input.isEditingValue()) {
			return false;
		}
		if (!input.keyPressed(event)) return false;
		if (event.key() == GLFW.GLFW_KEY_ESCAPE) screen.setFocused(null);
		return true;
	}
}
