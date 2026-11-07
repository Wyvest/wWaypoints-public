package com.wwaypoints.client.screen;

import com.google.gson.JsonParser;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.WaypointStorage;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ImportExportRestoreFailureTest {
	@TempDir Path directory;

	@Test void unwritableDimensionDoesNotReportSuccessfulRestoration() throws Exception {
		ModPaths.setGameDirOverrideForTests(directory);
		try {
			Path target = WaypointStorage.getPathForDimensionId("restore-fixture", "minecraft:overworld");
			Files.createDirectories(target);
			var data = JsonParser.parseString("""
				{"worlds":[{"worldId":"restore-fixture","dimensions":{"minecraft:overworld":{"version":9,"waypoints":[]}}}]}
				""").getAsJsonObject();
			assertFalse(ImportExportDataService.applyImportMultipleWorldsAsStored(data));
			assertTrue(Files.isDirectory(target));
		} finally {
			ModPaths.setGameDirOverrideForTests(null);
		}
	}
}
