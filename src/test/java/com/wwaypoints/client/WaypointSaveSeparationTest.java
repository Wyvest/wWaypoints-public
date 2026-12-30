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

class WaypointSaveSeparationTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";
	private static final String WORLD_ID = "sp_North_Base";
	@TempDir Path directory;
	private final WaypointStorage.WorldLocation previousLocation = WaypointStorage.getActiveLocation();

	@BeforeEach void useTemporaryGameDirectory() {
		WaypointStorage.flushPendingSaves();
		ModPaths.setGameDirOverrideForTests(directory);
		SaveMigration.resetForTests();
	}

	@AfterEach void restoreGameDirectory() {
		WaypointStorage.flushPendingSaves();
		WaypointStorage.setActiveLocation(previousLocation);
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test void anOrdinaryWorldKeepsItsFolderAndNothingIsCreated() throws Exception {
		Path world = world("North Base", true);
		world("Somewhere Else", true);
		join(world);
		save(OVERWORLD, "home");
		byte[] before = Files.readAllBytes(shared().resolve("minecraft_overworld.json"));

		join(world);

		assertEquals("North_Base", WaypointStorage.getActiveLocation().safeName());
		assertEquals(List.of("home"), ids(OVERWORLD));
		assertArrayEquals(before, Files.readAllBytes(shared().resolve("minecraft_overworld.json")));
		assertEquals(List.of("North_Base"), names(shared().getParent()));
	}

	@Test void aFolderThatIsNotAWorldIsNotACollision() throws Exception {
		Path world = world("North Base", true);
		Files.createDirectories(world.resolveSibling("North_Base"));
		join(world);
		assertEquals("North_Base", WaypointStorage.getActiveLocation().safeName());
	}

	@Test void aNewWorldNeitherShowsNorDeletesTheWaypointsOfTheOldOne() throws Exception {
		Path old = world("North Base", true);
		join(old);
		save(OVERWORLD, "home");
		Path created = world("North_Base", false);

		join(created);
		assertEquals(List.of(), ids(OVERWORLD));
		save(OVERWORLD, "new");
		join(old);

		assertEquals(List.of("home"), ids(OVERWORLD));
		join(created);
		assertEquals(List.of("new"), ids(OVERWORLD));
	}

	@Test void twoWorldsThatAlreadyShareAFolderBothKeepEverythingAndThenSeparate() throws Exception {
		Path first = world("North Base", true);
		join(first);
		save(OVERWORLD, "one", "two");
		save(NETHER, "portal");
		Path second = world("North_Base", true);

		join(second);
		assertEquals(List.of("one", "two"), ids(OVERWORLD));
		assertEquals(List.of("portal"), ids(NETHER));
		save(OVERWORLD, "two");
		join(first);

		assertEquals(List.of("one", "two"), ids(OVERWORLD));
		assertEquals(List.of("portal"), ids(NETHER));
		assertEquals("North_Base", WaypointStorage.getActiveLocation().safeName(), "the last world keeps the existing folder");
		save(OVERWORLD, "one");
		join(second);
		assertEquals(List.of("two"), ids(OVERWORLD));
	}

	@Test void aSeparatedWorldKeepsItsFolderAfterTheOtherWorldIsDeleted() throws Exception {
		Path first = world("North Base", true);
		join(first);
		save(OVERWORLD, "shared");
		Path second = world("North_Base", true);
		join(second);
		save(OVERWORLD, "own");
		Files.delete(first.resolve("level.dat"));

		join(second);

		assertEquals(List.of("own"), ids(OVERWORLD));
	}

	@Test void aWorldCreatedAgainDoesNotShowTheWaypointsOfTheDeletedOne() throws Exception {
		Path first = world("North Base", true);
		Path second = world("North_Base", true);
		join(first);
		save(OVERWORLD, "first");
		join(second);
		save(OVERWORLD, "second");
		assertEquals("North_Base", WaypointStorage.getActiveLocation().safeName());
		// Deleted and created again: the same name, but nobody has played it yet.
		Files.delete(second.resolve("playerdata/player.dat"));

		join(second);

		assertEquals(List.of(), ids(OVERWORLD));
		join(first);
		assertEquals(List.of("first"), ids(OVERWORLD));
	}

	@Test void aBrandNewWorldWithItsOwnNameUsesTheOrdinaryFolder() throws Exception {
		world("Somewhere Else", true);
		join(world("North Base", false));
		assertEquals("North_Base", WaypointStorage.getActiveLocation().safeName());
	}

	@Test void worldNamesWithoutLatinLettersAreSeparated() throws Exception {
		Path first = world("\u041c\u0438\u0440", true);
		Path second = world("\u0414\u043e\u043c", true);
		Path third = world("\u041b\u0435\u0441", false);
		join(first);
		save(OVERWORLD, "first");
		join(second);
		save(OVERWORLD, "second");
		join(third);
		save(OVERWORLD, "third");

		join(first);
		assertEquals(List.of("first"), ids(OVERWORLD));
		join(second);
		assertEquals(List.of("second"), ids(OVERWORLD));
		join(third);
		assertEquals(List.of("third"), ids(OVERWORLD));
	}

	@Test void aFailedCopyKeepsUsingTheSharedFolder() throws Exception {
		Path first = world("North Base", true);
		join(first);
		save(OVERWORLD, "home");
		Path second = world("North_Base", true);
		// A file where the separate folder has to go makes the copy fail on every system.
		Path obstacle = shared().resolveSibling(WaypointSaveSeparation.ownName("North_Base", "North_Base"));
		Files.writeString(obstacle, "in the way");

		join(second);

		assertEquals("North_Base", WaypointStorage.getActiveLocation().safeName());
		assertEquals(List.of("home"), ids(OVERWORLD));
		assertEquals("in the way", Files.readString(obstacle));
	}

	@Test void theSeparateFolderShowsTheWorldNameInManageSaves() throws Exception {
		join(world("North_Base", true));
		save(OVERWORLD, "home");
		join(world("North Base", true));

		assertEquals(Set.of("North_Base", "North Base"), WaypointSaveCatalog.list().stream()
			.map(WaypointSaveCatalog.Save::title).collect(java.util.stream.Collectors.toSet()));
	}

	/** The two steps a join does: separate if needed, then resolve the folder. */
	private static void join(Path world) {
		WaypointStorage.finishPendingSaves();
		WaypointSaveSeparation.separateWorld(world);
		WaypointStorage.setActiveLocation(WaypointSaveSeparation.currentWorld(world));
	}

	private Path world(String name, boolean played) throws Exception {
		Path world = directory.resolve("saves").resolve(name);
		Files.createDirectories(world.resolve("playerdata"));
		Files.writeString(world.resolve("level.dat"), "level");
		if (played) Files.writeString(world.resolve("playerdata/player.dat"), "player");
		return world;
	}

	private static Path shared() {
		return ModPaths.worldDir(ModPaths.WorldKind.SINGLEPLAYER, "North_Base");
	}

	private static void save(String dimension, String... ids) {
		List<Waypoint> waypoints = java.util.Arrays.stream(ids).map(id ->
			new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL)).toList();
		WaypointStorage.saveByDimensionId(WORLD_ID, dimension, waypoints, Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), List.of());
	}

	private static List<String> ids(String dimension) {
		return WaypointStorage.loadByDimensionId(WORLD_ID, dimension).waypoints().stream().map(Waypoint::getId).sorted().toList();
	}

	private static List<String> names(Path folder) throws Exception {
		try (var files = Files.list(folder)) {
			return files.map(path -> path.getFileName().toString()).sorted().toList();
		}
	}
}
