package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyInputServiceTest {
	//? if >=1.21.9 {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
		Identifier.fromNamespaceAndPath("wwaypoints", "key_input_service_test")
	);
	//?} else
	//private static final String CATEGORY = "key.categories.wwaypoints.test";

	@Test
	void applyingConflictingKeyPreservesExistingMapping() {
		KeyMapping attack = new KeyMapping(
			"key.attack",
			InputConstants.Type.MOUSE,
			InputConstants.getKey("key.mouse.left").getValue(),
			CATEGORY
		);
		KeyMapping waypoint = new KeyMapping(
			"key.wwaypoints.test.waypoint",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			CATEGORY
		);
		InputConstants.Key mouseLeft = InputConstants.getKey("key.mouse.left");

		KeyInputService.applyRebind(waypoint, mouseLeft, new KeyMapping[] { attack, waypoint }, List.of());

		assertEquals("key.mouse.left", attack.saveString());
		assertEquals("key.mouse.left", waypoint.saveString());
	}

	@Test
	void applyingPresetConflictUnbindsOnlyOtherPreset() {
		KeyMapping attack = mapping("key.attack", InputConstants.Type.MOUSE, InputConstants.getKey("key.mouse.left").getValue());
		KeyMapping openMenu = mapping("key.wwaypoints.open_menu", InputConstants.Type.MOUSE, InputConstants.getKey("key.mouse.left").getValue());
		KeyMapping firstPreset = mapping("key.wwaypoints.test.first_preset", InputConstants.Type.MOUSE, InputConstants.getKey("key.mouse.left").getValue());
		KeyMapping secondPreset = mapping("key.wwaypoints.test.second_preset", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN);
		InputConstants.Key mouseLeft = InputConstants.getKey("key.mouse.left");

		KeyInputService.applyRebind(
			secondPreset,
			mouseLeft,
			new KeyMapping[] { attack, openMenu, firstPreset, secondPreset },
			List.of(firstPreset, secondPreset)
		);

		assertEquals("key.mouse.left", attack.saveString());
		assertEquals("key.mouse.left", openMenu.saveString());
		assertEquals("key.keyboard.unknown", firstPreset.saveString());
		assertEquals("key.mouse.left", secondPreset.saveString());
	}

	@Test
	void clearingPresetDoesNotChangeOtherPreset() {
		KeyMapping firstPreset = mapping("key.wwaypoints.test.clear_first_preset", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J);
		KeyMapping secondPreset = mapping("key.wwaypoints.test.clear_second_preset", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J);
		InputConstants.Key unknown = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_UNKNOWN);

		KeyInputService.applyRebind(
			secondPreset,
			unknown,
			new KeyMapping[] { firstPreset, secondPreset },
			List.of(firstPreset, secondPreset)
		);

		assertEquals("key.keyboard.j", firstPreset.saveString());
		assertEquals("key.keyboard.unknown", secondPreset.saveString());
	}

	@Test
	void presetConflictScopeAppliesOnlyToPresetTargets() {
		KeyMapping openMenu = mapping("key.wwaypoints.test.scope_open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M);
		KeyMapping firstPreset = mapping("key.wwaypoints.test.scope_first_preset", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J);
		KeyMapping secondPreset = mapping("key.wwaypoints.test.scope_second_preset", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K);
		List<KeyMapping> presets = List.of(firstPreset, secondPreset);

		assertEquals(presets, ModKeybindings.selectPresetConflictMappings(firstPreset, presets));
		assertTrue(ModKeybindings.selectPresetConflictMappings(openMenu, presets).isEmpty());
	}

	private static KeyMapping mapping(String name, InputConstants.Type type, int keyCode) {
		return new KeyMapping(name, type, keyCode, CATEGORY);
	}
}
