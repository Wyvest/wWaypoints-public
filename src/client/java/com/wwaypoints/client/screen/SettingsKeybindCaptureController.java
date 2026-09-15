package com.wwaypoints.client.screen;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class SettingsKeybindCaptureController {
	private SettingsKeybindCaptureController() {
	}

	static boolean active(SettingsScreen screen) {
		return screen != null && screen.editingKeyMapping != null;
	}

	static void begin(SettingsScreen screen, KeyMapping mapping) {
		if (screen == null || mapping == null) {
			return;
		}
		KeyMapping previous = screen.editingKeyMapping;
		screen.setFocused(null);
		EditBox searchBox = screen.settingsSearchBox;
		if (searchBox != null) {
			searchBox.setFocused(false);
		}

		screen.editingKeyMapping = mapping;
		screen.editingKeybindPage = screen.page;
		updateButton(screen, previous);
		updateButton(screen, mapping);
	}

	static void cancel(SettingsScreen screen, boolean refreshButton) {
		if (screen == null) {
			return;
		}
		KeyMapping previous = screen.editingKeyMapping;
		screen.editingKeyMapping = null;
		screen.editingKeybindPage = null;
		if (refreshButton) {
			updateButton(screen, previous);
		}
	}

	static void complete(SettingsScreen screen, InputConstants.Key key) {
		if (screen == null) {
			return;
		}
		KeyMapping mapping = screen.editingKeyMapping;
		if (mapping != null) {
			WaypointsClient.rebindKeyMapping(mapping, key);
			cancel(screen, false);
			refreshButtons(screen);
		}
	}

	static boolean handleKey(SettingsScreen screen, net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			complete(screen, null);
			return true;
		}
		InputConstants.Key key = WaypointsClient.resolveInputKey(event);
		if (key != null) {
			complete(screen, key);
		}
		return true;
	}

	static boolean handleKeyReleased(SettingsScreen screen, net.minecraft.client.input.KeyEvent event) {
		InputConstants.Key key = WaypointsClient.resolveInputKey(event);
		if (key != null) {
			complete(screen, key);
		}
		return true;
	}

	static Component label(SettingsScreen screen, KeyMapping mapping) {
		return mapping != null && screen != null && mapping == screen.editingKeyMapping
			? Component.literal("> Press key <")
			: WaypointsClient.getKeybindDisplayLabel(mapping);
	}

	private static void updateButton(SettingsScreen screen, KeyMapping mapping) {
		if (screen != null && mapping != null) {
			UiButton button = screen.keybindButtons.get(mapping);
			if (button != null) {
				button.setMessage(label(screen, mapping));
			}
		}
	}

	private static void refreshButtons(SettingsScreen screen) {
		if (screen == null) {
			return;
		}
		for (java.util.Map.Entry<KeyMapping, UiButton> entry : screen.keybindButtons.entrySet()) {
			KeyMapping mapping = entry.getKey();
			UiButton button = entry.getValue();
			if (mapping != null && button != null) {
				button.setMessage(label(screen, mapping));
			}
		}
	}
}







