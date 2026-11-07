package com.wwaypoints.client.screen;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Native Screen construction needs a running client; guard its capture wiring here. */
class PresetBlockPropertiesDragTest {
	@Test void modalStartsCaptureAndDoesNotGateCapturedDragsOnPointerBounds() throws Exception {
		Path screens = Path.of("src/client/java/com/wwaypoints/client/screen");
		String modal = Files.readString(screens.resolve("PresetLibraryBlockPropertiesModal.java"));
		String screen = Files.readString(screens.resolve("PresetLibraryScreen.java"));
		assertTrue(modal.contains("screen.setDragging(true)"));
		int start = screen.indexOf("public boolean mouseDragged");
		int modalStart = screen.indexOf("if (blockPropertiesModal.active())", start);
		int end = screen.indexOf("if (renameBox", modalStart);
		String drag = screen.substring(modalStart, end);
		assertFalse(drag.contains("contains(this"));
		assertTrue(drag.contains("super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale)"));
	}
}
