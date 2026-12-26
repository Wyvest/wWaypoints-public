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
		for (String path : List.of("the_nether", "nether", "the_end", "end", "overworld", "game_world", "game_nether")) {
			assertNull(dimension("dim%example$" + path), path);
		}
		assertNull(dimension("dim%minecraft$arena_the_end"));
		assertNull(dimension("dim%7"));
		assertNull(dimension("DIM7"));
		assertEquals(DimensionKey.NETHER, dimension("dim%-1"));
		assertEquals(DimensionKey.END, dimension("dim%minecraft$the_end"));
		assertEquals(DimensionKey.NETHER, dimension("dim%minecraft$game_nether"));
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
		assertTrue(scan.hasUnsupportedDimensions());
	}

	@Test
	void onlyTheExactServerNameIsPreselected() {
		var current = profile("Multiplayer_play.example.net");
		assertSame(current, server("play.example.net", profile("Multiplayer_play.example.net.au"), current));
		assertSame(current, server("PLAY.example.net.:25570", current));
		for (String other : List.of("playexample.net", "play-example.net", "play_example.net", "play.example.net.au", "play.example.net_25570")) {
			assertNull(server("play.example.net:25570", profile("Multiplayer_" + other)), other);
		}
		assertNull(server("play.example.net", current, profile("multiplayer_PLAY.example.net")), "two saves match");
		assertNull(server("", current));
	}

	@Test
	void xaeroNameEncodingsAreRecognized() {
		var underscore = profile("Multiplayer_my%us%server.example.net");
		assertSame(underscore, server("my_server.example.net", underscore));
		var ipv6 = profile("Multiplayer_2001.db8..1");
		assertSame(ipv6, server("[2001:db8::1]:25565", ipv6));
		var world = profile("My%us%World %lb%1%rb%");
		assertSame(world, world("My_World [1]", world));
		assertNull(world("My World 1", world));
		assertNull(world("Base", profile("base")));
		assertNull(world("\u4e16\u754c1", profile("\u65b01")));
		assertNull(world(null, world));
	}

	private static XaeroWaypointImporter.Profile server(String address, XaeroWaypointImporter.Profile... profiles) {
		return XaeroWaypointImporter.uniqueProfileMatch(List.of(profiles), XaeroWaypointImporter.serverFolderNames(address));
	}

	private static XaeroWaypointImporter.Profile world(String folder, XaeroWaypointImporter.Profile... profiles) {
		return XaeroWaypointImporter.uniqueProfileMatch(List.of(profiles), XaeroWaypointImporter.worldFolderNames(folder));
	}

	private static DimensionKey dimension(String folder) {
		return XaeroWaypointImporter.dimensionFromPath(WORLD.resolve(folder).resolve("mw$default_1.txt"), WORLD);
	}

	private static XaeroWaypointImporter.Profile profile(String key) {
		return new XaeroWaypointImporter.Profile(Path.of("saves"), key, key);
	}
}
