package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KeyInputServiceTest {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
		Identifier.fromNamespaceAndPath("wwaypoints", "key_input_service_test")
	);

	@Test
	void applyingConflictingKeyPreservesExistingMapping() {
		KeyMapping attack = new KeyMapping(
			"key.attack",
			InputConstants.Type.MOUSE,
			GLFW.GLFW_MOUSE_BUTTON_LEFT,
			CATEGORY
		);
		KeyMapping waypoint = new KeyMapping(
			"key.wwaypoints.test.waypoint",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			CATEGORY
		);
		InputConstants.Key mouseLeft = InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LEFT);

		KeyInputService.applyRebind(waypoint, mouseLeft, new KeyMapping[] { attack, waypoint });

		assertEquals("key.mouse.left", attack.saveString());
		assertEquals("key.mouse.left", waypoint.saveString());
	}
}
