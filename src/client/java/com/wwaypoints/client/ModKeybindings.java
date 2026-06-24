package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class ModKeybindings {
	private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("wwaypoints", "wwaypoints"));
	private static final KeyMapping.Category KEY_CATEGORY_EXTRAS = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("wwaypoints", "extras"));

	private KeyMapping createWaypoint;
	private KeyMapping openWaypointMenu;
	private KeyMapping openWaypointSettings;
	private KeyMapping toggleSneak;
	private KeyMapping hideWaypoints;
	private KeyMapping clearUnlocked;
	private KeyMapping signGuiPopupToggle;

	public void register(int vanillaSneakOrder) {
		createWaypoint = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.create_waypoint",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_N,
			KEY_CATEGORY
		));
		openWaypointMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.open_menu",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_M,
			KEY_CATEGORY
		));
		openWaypointSettings = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.open_settings",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_K,
			KEY_CATEGORY
		));
		toggleSneak = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.toggle_sneak",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			KEY_CATEGORY_EXTRAS,
			vanillaSneakOrder
		));
		hideWaypoints = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.hide_waypoints",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			KEY_CATEGORY
		));
		clearUnlocked = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.clear_unlocked",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_MINUS,
			KEY_CATEGORY
		));
		signGuiPopupToggle = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.sign_gui_popup_toggle",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			KEY_CATEGORY_EXTRAS
		));
	}

	public KeyMapping createWaypoint() {
		return createWaypoint;
	}

	public KeyMapping openWaypointMenu() {
		return openWaypointMenu;
	}

	public KeyMapping openWaypointSettings() {
		return openWaypointSettings;
	}

	public KeyMapping toggleSneak() {
		return toggleSneak;
	}

	public KeyMapping hideWaypoints() {
		return hideWaypoints;
	}

	public KeyMapping clearUnlocked() {
		return clearUnlocked;
	}

	public KeyMapping signGuiPopupToggle() {
		return signGuiPopupToggle;
	}

	public void resetToDefaults() {
		Minecraft mc = Minecraft.getInstance();
		for (KeyMapping mapping : new KeyMapping[] {
			createWaypoint,
			openWaypointMenu,
			openWaypointSettings,
			toggleSneak,
			hideWaypoints,
			clearUnlocked,
			signGuiPopupToggle
		}) {
			if (mapping == null) {
				continue;
			}
			try {
				mapping.setKey(mapping.getDefaultKey());
			} catch (Throwable ignored) {
			}
		}
		try {
			KeyMapping.resetMapping();
		} catch (Throwable ignored) {
		}
		try {
			if (mc != null && mc.options != null) {
				mc.options.save();
			}
		} catch (Throwable ignored) {
		}
	}
}
