package com.wwaypoints.client.screen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The OneClient windows are not compiled for every target, so check that they use the shared rules. */
class OneClientEditorInputContractTest {
	private static final Path WINDOWS = Path.of("src/oneclient/kotlin/com/wwaypoints/client/screen");

	@Test
	void pastedCoordinatesAreRecognisedBeforeTheLengthOfTheChangeIsConsidered() throws IOException {
		String editor = Files.readString(WINDOWS.resolve("OneClientWaypointEditor.kt"));
		int triple = editor.indexOf("isCoordinateTriple(next)");
		assertTrue(triple >= 0 && triple < editor.indexOf("added == 1 &&"));
	}

	@Test
	void theIconPickerChecksAnItemBeforeBuildingIt() throws IOException {
		String picker = Files.readString(WINDOWS.resolve("OneClientPickersIcons.kt"));
		int ready = picker.indexOf("WaypointIcons.isUsableIconItem(it)");
		assertTrue(ready >= 0 && ready < picker.indexOf("ItemStack(item)"));
		assertTrue(picker.contains("Join a world or server to choose a Minecraft item icon."));
	}
}
