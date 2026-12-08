package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Classic preset popups opened while OneClient windows are active must open their native window. */
final class OneClientPresetRoutesContractTest {
	private static final Path NATIVE = Path.of("src/oneclient/kotlin/com/wwaypoints/client/screen");

	@Test
	void stylistBlockPropertiesOpensTheNativeEditor() throws IOException {
		String routes = Files.readString(NATIVE.resolve("OneClientPresetLibraryRoutes.kt"));
		int route = routes.indexOf("OneClientRoutes.register(PresetBlockPropertiesScreen::class.java)");
		assertTrue(route >= 0, "Route the classic preset Block Properties popup (opened from a stylist layer)");
		assertTrue(routes.indexOf("OneClientPresetBlockPropertiesWindow(", route) > route,
			"The route must open the same native editor the Preset Library uses");
	}
}
