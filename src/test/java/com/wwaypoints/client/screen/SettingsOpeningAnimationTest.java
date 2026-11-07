package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsOpeningAnimationTest {
	@Test
	void keybindAndModMenuChooseDifferentOpeningPolicies() throws Exception {
		Path client = Path.of("src/client/java/com/wwaypoints/client");
		String keybind = Files.readString(client.resolve("WaypointKeybindHandler.java"));
		String modMenu = Files.readString(client.resolve("ModMenuEntry.java"));
		String screen = Files.readString(client.resolve("screen/SettingsScreen.java"));
		assertTrue(keybind.contains("new com.wwaypoints.client.screen.SettingsScreen(parent)"));
		assertTrue(modMenu.contains("new SettingsScreen(parent, false)"));
		assertTrue(screen.contains("this(parent, true);"));
		assertTrue(screen.contains("animateOpen ? System.currentTimeMillis() : 0L"));
	}

	@Test
	void openingWithoutAnimationUsesCompletedProgress() {
		assertEquals(1.0F, UiAnimations.progress(0L, 220L));
	}
}
