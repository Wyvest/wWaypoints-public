package com.wwaypoints.client.screen;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsResetCancelTest {
	@Test
	void cancelLeavesScreenRestorationToThePopupWithoutResettingOrReopeningSettings() throws Exception {
		Path screens = Path.of("src/client/java/com/wwaypoints/client/screen");
		String actions = Files.readString(screens.resolve("SettingsConfigActions.java"));
		String reset = actions.substring(actions.indexOf("static void resetAllSettings("),
			actions.indexOf("static boolean copyStylistDefaults("));
		assertTrue(reset.matches("(?s).*confirmed -> \\{\\s*if \\(!confirmed\\) \\{\\s*"
			+ "(?://[^\\n]*\\n\\s*)?return;\\s*\\}\\s*WaypointsClient\\.resetConfigToDefaults\\(\\);.*"),
			"Cancel must exit before resetting config or constructing a replacement settings screen");
		String popup = Files.readString(screens.resolve("StyledConfirmPopupScreen.java")).replace("\r\n", "\n");
		assertTrue(popup.contains("() -> finish(false)"));
		assertTrue(popup.contains("ClientScreenCompat.screen(minecraft) == before) {\n\t\t\tcloseToParent();"));
	}
}
