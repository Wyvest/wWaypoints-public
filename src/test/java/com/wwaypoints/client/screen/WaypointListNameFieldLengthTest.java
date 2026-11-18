package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** WWP-BR132: vanilla's 32-character EditBox default blocked typing into longer waypoint names. */
class WaypointListNameFieldLengthTest {
	private static final Path SCREEN_DIR = Path.of("src/client/java/com/wwaypoints/client/screen");

	@Test
	void nameFieldLimitIsWellAboveVanillaDefault() {
		assertTrue(WaypointListRules.NAME_FIELD_MAX_LENGTH > 32);
		assertEquals(WaypointListRules.NAME_FIELD_MAX_LENGTH, WaypointListRules.nameFieldMaxLength(null));
		assertEquals(WaypointListRules.NAME_FIELD_MAX_LENGTH, WaypointListRules.nameFieldMaxLength("Base"));
	}

	@Test
	void nameFieldLimitNeverTruncatesAnExistingName() {
		String longName = "x".repeat(WaypointListRules.NAME_FIELD_MAX_LENGTH + 40);
		assertEquals(longName.length(), WaypointListRules.nameFieldMaxLength(longName));
	}

	@Test
	void nameFieldRaisesItsLimitWhereverWaypointNamesAreLoaded() throws IOException {
		String init = Files.readString(SCREEN_DIR.resolve("WaypointListInitControlsCoordinator.java"));
		assertTrue(init.contains("screen.nameField.setMaxLength(WaypointListRules.NAME_FIELD_MAX_LENGTH);"));

		String selection = Files.readString(SCREEN_DIR.resolve("WaypointListSelectionDetailsController.java"));
		assertTrue(selection.contains("screen.nameField.setMaxLength(WaypointListRules.nameFieldMaxLength(waypointName));"));

		String bulk = Files.readString(SCREEN_DIR.resolve("WaypointListDetailsStateController.java"));
		assertTrue(bulk.contains("screen.nameField.setMaxLength(WaypointListRules.nameFieldMaxLength(value));"));
	}
}
