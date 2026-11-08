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

	@Test
	void waypointMenuShortcutAnimatesAndRetainsReturnDestination() throws Exception {
		Path screens = Path.of("src/client/java/com/wwaypoints/client/screen");
		String window = Files.readString(screens.resolve("WaypointListWindowControls.java"));
		String controls = Files.readString(screens.resolve("SettingsInitCoordinator.java"));
		String lifecycle = Files.readString(screens.resolve("SettingsScreenLifecycle.java"));
		assertTrue(window.contains("new SettingsScreen(screen)"));
		assertTrue(controls.contains("screen.parent instanceof WaypointListScreen"));
		assertTrue(controls.contains("backButton(screen.frameRight, screen.frameTop, screen::closeScreen)"));
		assertTrue(controls.contains("SettingsScreenLifecycle.closeFromHeader(screen)"));
		assertTrue(lifecycle.contains("setScreen(screen.parent)"));
		assertTrue(lifecycle.contains("menu.closeScreen();"));
	}
}
