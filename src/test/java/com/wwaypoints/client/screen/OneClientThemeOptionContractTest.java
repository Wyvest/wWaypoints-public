package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** WWP-BR144: Match OneClient may only be offered where its OneClient windows exist. */
final class OneClientThemeOptionContractTest {
	private static final Path SCREENS = Path.of("src/client/java/com/wwaypoints/client/screen");

	@Test
	void matchingIsUnavailableUntilTheNativeWindowsRegister() {
		assertFalse(OneConfigSettingsEntry.canMatchOneClient());
		assertFalse(OneConfigSettingsEntry.nativeUi());
	}

	@Test
	void classicThemeRowRequiresTheNativeWindows() throws IOException {
		String page = Files.readString(SCREENS.resolve("SettingsGeneralPage.java")).replace("\r\n", "\n");
		assertTrue(page.contains("if (OneConfigSettingsEntry.canMatchOneClient()) {\n\t\t\ty = addThemeRow("),
			"OneConfig being installed is not enough: only some builds ship the OneClient windows");
	}

	@Test
	void fallbackOneConfigRowsDoNotOfferTheTheme() throws IOException {
		// These rows are registered only when the native windows are missing.
		String entry = Files.readString(SCREENS.resolve("OneConfigSettingsEntry.java"));
		assertFalse(entry.contains("addSwitch(\"matchOneClientTheme\""));
	}
}
