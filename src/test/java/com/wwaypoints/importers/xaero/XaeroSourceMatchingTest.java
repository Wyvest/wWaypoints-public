package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.WaypointStorage.DimensionKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class XaeroSourceMatchingTest {
	private static final Path WORLD = Path.of("xaero", "minimap", "World");

	@TempDir Path directory;

	@Test
	void customDimensionsAreNotImportedAsTheOverworld() {
		assertNull(dimension("dim%example$mines"));
		assertNull(dimension("dim%7"));
		assertNull(dimension("DIM7"));
		assertEquals(DimensionKey.NETHER, dimension("dim%-1"));
		assertEquals(DimensionKey.END, dimension("dim%minecraft$the_end"));
		assertEquals(DimensionKey.OVERWORLD, dimension("dim%0"));
		assertEquals(DimensionKey.OVERWORLD, dimension("dimension notes"));
		assertEquals(DimensionKey.OVERWORLD, XaeroWaypointImporter.dimensionFromPath(WORLD.resolve("waypoints.txt"), WORLD));
		Path nested = Path.of("dim%example$mines", "World");
		assertEquals(DimensionKey.OVERWORLD, XaeroWaypointImporter.dimensionFromPath(nested.resolve("waypoints.txt"), nested));
	}

	@Test
	void skippedCustomDimensionWaypointsAreReported() throws Exception {
		Path world = directory.resolve("xaero/minimap/World");
		for (String dimension : List.of("dim%0", "dim%example$mines")) {
			Files.createDirectories(world.resolve(dimension));
			Files.writeString(world.resolve(dimension).resolve("mw$default_1.txt"), "waypoint:Home:H:1:64:2:3:false:0:gui.xaero_default\n");
		}
		var scan = XaeroWaypointImporter.scan(directory).scansByProfile().values().iterator().next();
		assertEquals(1, scan.total());
		assertEquals(1, scan.failedLines());
	}

	private static DimensionKey dimension(String folder) {
		return XaeroWaypointImporter.dimensionFromPath(WORLD.resolve(folder).resolve("mw$default_1.txt"), WORLD);
	}
}
