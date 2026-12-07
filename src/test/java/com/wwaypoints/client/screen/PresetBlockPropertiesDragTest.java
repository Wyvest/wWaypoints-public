package com.wwaypoints.client.screen;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Native Screen construction needs a running client; guard its capture wiring here. */
class PresetBlockPropertiesDragTest {
	@Test void modalStartsCaptureAndDoesNotGateCapturedDragsOnPointerBounds() throws Exception {
		Path screens = Path.of("src/client/java/com/wwaypoints/client/screen");
		String modal = Files.readString(screens.resolve("PresetBlockPropertiesScreen.java"));
		String base = Files.readString(screens.resolve("ScaledModalScreen.java"));
		assertTrue(modal.contains("edits.begin()"));
		assertTrue(modal.contains("super.mouseClicked(event, doubleClick)"));
		assertTrue(modal.contains("super.mouseReleased(event)"));
		assertFalse(modal.contains("boolean mouseDragged("));
		assertTrue(base.contains("super.mouseDragged(scale(event), dragX / screenScale, dragY / screenScale)"));
	}
}
