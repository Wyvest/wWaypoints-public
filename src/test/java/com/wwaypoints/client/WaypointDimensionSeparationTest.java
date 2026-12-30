package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WaypointDimensionSeparationTest {
	private static final String SLASH = "example:moon/base";
	private static final String UNDERSCORE = "example:moon_base";
	private static final String SHARED_FILE = "example_moon_base.json";
	private static final Set<String> BOTH = Set.of("minecraft:overworld", SLASH, UNDERSCORE);
	@TempDir Path directory;
	private final WaypointStorage.WorldLocation previousLocation = WaypointStorage.getActiveLocation();
	private Path save;

	@BeforeEach void useTemporaryGameDirectory() {
		WaypointStorage.flushPendingSaves();
		ModPaths.setGameDirOverrideForTests(directory);
		SaveMigration.resetForTests();
		var home = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, "example.invalid");
		WaypointStorage.setActiveLocation(home);
		save = ModPaths.worldDir(home.kind(), home.safeName());
	}

	@AfterEach void restoreGameDirectory() {
		WaypointStorage.flushPendingSaves();
		WaypointStorage.setActiveLocation(previousLocation);
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test void aCustomDimensionOnItsOwnKeepsItsFile() throws Exception {
		Set<String> dimensions = Set.of("minecraft:overworld", SLASH, "example:other");
		save(SLASH, "base");
		assertEquals(List.of("base"), enter(SLASH, dimensions));
		assertEquals(List.of(SHARED_FILE), files());
	}

	@Test void nothingChangesWhileTheOtherDimensionIsNotKnownToExist() throws Exception {
		save(SLASH, "base");
		assertEquals(List.of("base"), enter(SLASH, Set.of()));
		assertEquals(List.of("base"), enter(UNDERSCORE, Set.of(SLASH)));
		assertEquals(List.of(SHARED_FILE), files());
	}

	@Test void existingWaypointsStayInBothDimensionsAndThenSeparate() throws Exception {
		save(SLASH, "one", "two");
		byte[] shared = Files.readAllBytes(save.resolve(SHARED_FILE));

		assertEquals(List.of("one", "two"), enter(UNDERSCORE, BOTH));
		save(UNDERSCORE, "two");

		assertArrayEquals(shared, Files.readAllBytes(save.resolve(SHARED_FILE)));
		assertEquals(List.of("one", "two"), enter(SLASH, BOTH));
		save(SLASH, "one");
		assertEquals(List.of("two"), enter(UNDERSCORE, BOTH));
		assertEquals(List.of("one"), enter(SLASH, BOTH));
		assertEquals(2, files().size());
		assertFalse(WaypointStorage.sameDimensionFile(WaypointStorage.getActiveLocation(), SLASH, UNDERSCORE));
	}

	@Test void newDimensionsStartEmptyAndSeparate() {
		assertEquals(List.of(), enter(SLASH, BOTH));
		save(SLASH, "slash");
		assertEquals(List.of(), enter(UNDERSCORE, BOTH));
		save(UNDERSCORE, "underscore");
		assertEquals(List.of("slash"), enter(SLASH, BOTH));
		assertEquals(List.of("underscore"), enter(UNDERSCORE, BOTH));
	}

	@Test void aSharedFileThatOnlyHasABackupIsCopiedFromTheBackup() throws Exception {
		save(SLASH, "base");
		Files.move(save.resolve(SHARED_FILE), save.resolve(SHARED_FILE + ".bak"));
		assertEquals(List.of("base"), enter(UNDERSCORE, BOTH));
		assertEquals(List.of("base"), enter(SLASH, BOTH));
	}

	@Test void aDamagedSharedFileIsLeftAlone() throws Exception {
		Files.createDirectories(save);
		Files.writeString(save.resolve(SHARED_FILE), "damaged");
		assertEquals(List.of(), enter(SLASH, BOTH));
		assertEquals(List.of(SHARED_FILE), files());
		assertEquals("damaged", Files.readString(save.resolve(SHARED_FILE)));
	}

	@Test void vanillaDimensionsNeverMove() throws Exception {
		save("minecraft:the_nether", "portal");
		assertEquals(List.of("portal"), enter("minecraft:the_nether", Set.of("minecraft:the_nether", "minecraft:the/nether")));
		assertEquals(List.of("minecraft_the_nether.json"), files());
	}

	@Test void theSaveCatalogFindsTheSeparateFile() throws Exception {
		save(SLASH, "one");
		enter(UNDERSCORE, BOTH);
		save(UNDERSCORE, "two", "three");
		assertEquals(3, WaypointSaveCatalog.list().get(0).waypointCount());
		for (String listed : WaypointStorage.listDimensionIdsForActiveLocation()) {
			assertTrue(Files.exists(WaypointStorage.getPathForDimensionId("example.invalid", listed)), listed);
		}
	}

	private static List<String> enter(String dimension, Set<String> dimensions) {
		WaypointStorage.flushPendingSaves();
		WaypointStoragePaths.separateDimension(dimension, dimensions);
		return WaypointStorage.loadByDimensionId("example.invalid", dimension).waypoints().stream()
			.map(Waypoint::getId).sorted().toList();
	}

	private static void save(String dimension, String... ids) {
		List<Waypoint> waypoints = java.util.Arrays.stream(ids).map(id ->
			new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL)).toList();
		WaypointStorage.saveByDimensionId("example.invalid", dimension, waypoints, Map.of(), Map.of(), Map.of(),
			Set.of(), Set.of(), List.of());
	}

	private List<String> files() throws Exception {
		try (var files = Files.list(save)) {
			return files.filter(Files::isRegularFile).map(path -> path.getFileName().toString()).sorted().toList();
		}
	}
}
