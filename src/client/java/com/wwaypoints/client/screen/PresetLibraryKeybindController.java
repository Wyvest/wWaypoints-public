package com.wwaypoints.client.screen;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.preset.LabelPreset;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

final class PresetLibraryKeybindController {
	private PresetLibraryKeybindController() {
	}

	static Component label(PresetLibraryScreen screen, LabelPreset preset) {
		KeyMapping mapping = preset != null && preset.id != null ? WaypointsClient.getPresetCreateWaypointKey(preset.id) : null;
		if (mapping != null && mapping == screen.editingPresetKeyMapping) {
			return Component.literal("> Press key <");
		}
		return WaypointsClient.getKeybindDisplayLabel(mapping);
	}

	static boolean handleKeyPressed(PresetLibraryScreen screen, net.minecraft.client.input.KeyEvent event) {
		if (event == null || screen.editingPresetKeyMapping == null) {
			return false;
		}
		if (event.key() == screen.presetCaptureStartingKey) return true;
		KeyMapping mapping = screen.editingPresetKeyMapping;
		if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
			WaypointsClient.rebindKeyMapping(mapping, null);
		} else {
			InputConstants.Key key = WaypointsClient.resolveInputKey(event);
			if (key != null) {
				WaypointsClient.rebindKeyMapping(mapping, key);
			}
		}
		finish(screen);
		return true;
	}

	static boolean handleKeyReleased(PresetLibraryScreen screen, net.minecraft.client.input.KeyEvent event) {
		if (event == null || screen == null || screen.editingPresetKeyMapping == null) {
			return false;
		}
		if (event.key() == screen.presetCaptureStartingKey) {
			screen.presetCaptureStartingKey = GLFW.GLFW_KEY_UNKNOWN;
			return true;
		}
		InputConstants.Key key = WaypointsClient.resolveInputKey(event);
		if (key != null) {
			WaypointsClient.rebindKeyMapping(screen.editingPresetKeyMapping, key);
			finish(screen);
		}
		return true;
	}

	static boolean handleMouseClicked(PresetLibraryScreen screen, net.minecraft.client.input.MouseButtonEvent event) {
		if (event == null || screen == null || screen.editingPresetKeyMapping == null) {
			return false;
		}
		WaypointsClient.rebindKeyMapping(screen.editingPresetKeyMapping, InputConstants.Type.MOUSE.getOrCreate(event.button()));
		finish(screen);
		return true;
	}

	private static void finish(PresetLibraryScreen screen) {
		screen.editingPresetKeyMapping = null;
		screen.presetCaptureStartingKey = GLFW.GLFW_KEY_UNKNOWN;
		screen.init();
	}
}
