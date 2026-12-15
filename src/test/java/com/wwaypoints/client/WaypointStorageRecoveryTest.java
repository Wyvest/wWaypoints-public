package com.wwaypoints.client;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WaypointStorageRecoveryTest {
	@TempDir Path directory;
	private Path primary;

	@BeforeEach void setup() {
		ModPaths.setGameDirOverrideForTests(directory);
		primary = directory.resolve("minecraft_overworld.json");
	}

	@AfterEach void cleanup() {
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void legacyOverworldIsMigratedBeforeADetachedEditChecksTheFile() throws Exception {
		String id = "legacy";
		var previous = WaypointStorage.getActiveLocation();
		try {
			WaypointStorage.setActiveLocation(null);
			var dim = WaypointStorage.DimensionKey.OVERWORLD;
			Path old = WaypointStoragePaths.getLegacyPath(id);
			Files.createDirectories(old.getParent());
			Files.writeString(old, snapshot("Home").toString());
			assertFalse(Files.exists(WaypointStorage.getPath(id, dim)));
			var edit = WaypointFileEdit.begin(id, dim.id, null);
			var result = WaypointStorage.loadForUpdate(id, dim);
			assertEquals("Home", result.waypoints().get(0).getName());
			result.waypoints().get(0).setName("Moved");
			assertTrue(edit.save(result, () -> true));
			assertEquals("Moved", WaypointStorage.load(id, dim).waypoints().get(0).getName());
		} finally {
			WaypointStorage.setActiveLocation(previous);
		}
	}

	@Test void aDestinationChangeDuringValidationKeepsThePreviousFile() throws IOException {
		assertTrue(WaypointStorageWriter.write(primary, snapshot("Home")));
		byte[] original = Files.readAllBytes(primary);
		Path staged = primary.resolveSibling(primary.getFileName() + ".tmp");
		assertFalse(WaypointStorageWriter.write(primary, snapshot("Old import"), () -> !Files.exists(staged)));
		assertArrayEquals(original, Files.readAllBytes(primary));
		assertFalse(Files.exists(staged));
		assertTrue(WaypointStorageWriter.write(primary, snapshot("Farm")));
		assertEquals("Farm", readName(primary));
	}

	@Test void interruptedOrUnrecognizedSavesFallThroughToTheFirstReadableCopy() throws IOException {
		Files.writeString(directory.resolve("minecraft_overworld.json.bak"), snapshot("Home").toString());
		for (String content : List.of("", " \n ", "null", "13", "false", "not-json", "{}", "{\"format\":10}",
			"{\"format\":11,\"items\":null}", "{\"waypoints\":{}}", "{\"format\":10,\"items\":[false]}")) {
			Files.writeString(primary, content);
			assertNull(WaypointStorage.tryLoad(primary), content);
			assertEquals("Home", readName(primary), content);
			assertEquals(content, Files.readString(primary));
		}
	}

	@Test void aDeliberatelyEmptySaveTakesPrecedenceOverBackups() throws IOException {
		Files.writeString(directory.resolve("minecraft_overworld.json.bak"), snapshot("Deleted").toString());
		for (String empty : List.of("[]", "{\"waypoints\":[]}", "{\"format\":10,\"items\":[]}",
			"{\"format\":11,\"items\":[],\"v11Clumps\":[]}")) {
			Files.writeString(primary, empty);
			assertTrue(WaypointStorage.tryLoadWithBackups(primary).waypoints().isEmpty(), empty);
		}
	}

	@Test void ordinarySavesCannotReplaceTheOnlyDamagedCopyWithAnEmptyListOrNewPoint() throws IOException {
		Path staged = primary.resolveSibling(primary.getFileName() + ".tmp");
		Path backup = primary.resolveSibling(primary.getFileName() + ".bak");
		Path legacy = primary.resolveSibling(primary.getFileName() + ".pre-v11.bak");
		Files.writeString(backup, "broken");
		Files.writeString(legacy, "also broken");
		for (String damaged : List.of("{\"items\":[", "{}", " ", "{\"format\":10,\"items\":[false]}")) {
			Files.writeString(primary, damaged);
			JsonObject empty = snapshot("Empty");
			empty.getAsJsonArray("items").remove(0);
			for (JsonObject replacement : List.of(empty, snapshot("New"))) {
				assertFalse(WaypointStorageWriter.write(primary, replacement), damaged);
				assertEquals(damaged, Files.readString(primary));
				assertFalse(Files.exists(staged));
			}
		}
		assertEquals("broken", Files.readString(backup));
		assertEquals("also broken", Files.readString(legacy));
	}

	@Test void ordinaryEditsCanStillReplaceADamagedPrimaryWhenRecoverySucceeded() throws IOException {
		Path backup = primary.resolveSibling(primary.getFileName() + ".bak");
		Files.writeString(backup, snapshot("Home").toString());
		Files.writeString(primary, "{");
		assertEquals("Home", readName(primary));
		assertTrue(WaypointStorageWriter.write(primary, snapshot("Moved")));
		assertEquals("Moved", readName(primary));
		assertEquals("Home", readName(backup));
	}

	@Test void replacementRequiresAnIndependentCopyOfTheSameDamagedBytes() throws IOException {
		Path backup = primary.resolveSibling(primary.getFileName() + ".bak");
		Files.writeString(primary, "{lost");
		Files.writeString(backup, "{diff");
		assertFalse(WaypointStorageWriter.write(primary, snapshot("Moved"), () -> true, primary));
		assertFalse(WaypointStorageWriter.write(primary, snapshot("Moved"), () -> true, backup));
		assertEquals("{lost", Files.readString(primary));
		assertEquals("{diff", Files.readString(backup));
	}

	@Test void blankLegacyAndRecentBackupsCannotMaskAnOlderGoodCopy() throws IOException {
		Path backups = Files.createDirectories(directory.resolve("backups"));
		Files.writeString(primary, "{");
		Files.writeString(directory.resolve("minecraft_overworld.json.bak"), " ");
		Path first = backups.resolve("minecraft_overworld.2026-01-01_00-00-00.json");
		Files.writeString(first, snapshot("Village").toString());
		Files.setLastModifiedTime(first, FileTime.fromMillis(1_700_000_000_000L));
		Files.writeString(backups.resolve("minecraft_overworld.2026-01-01_00-00-01.json"), "null");
		Files.writeString(backups.resolve("minecraft_overworld_mine.2026-01-01_00-00-02.json"), snapshot("Unrelated").toString());
		assertEquals("Village", readName(primary));
	}

	@Test void rapidSavesKeepThreeDistinctReadableRevisionsAndIgnoreOtherDimensions() throws IOException {
		Path backups = Files.createDirectories(directory.resolve("backups"));
		Path other = backups.resolve("minecraft_overworld_mine.2026-01-01_00-00-00.json");
		Files.writeString(other, "unrelated");
		for (int i = 0; i <= 5; ++i) {
			WaypointStorageWriter.write(primary, snapshot("Base " + i));
			// Multiple writes within one second still have a deterministic file-age order.
			Files.setLastModifiedTime(primary, FileTime.fromMillis(1_700_000_000_000L + i * 1000L));
		}
		WaypointStorageWriter.write(primary, snapshot("Base 5"));
		Set<String> revisions = new HashSet<>();
		try (var files = Files.list(backups)) {
			List<Path> snapshots = files.filter(path -> WaypointBackupStore.isBackupOf(primary, path)).toList();
			assertEquals(3, snapshots.size());
			for (Path snapshot : snapshots) revisions.add(readName(snapshot));
		}
		assertEquals(Set.of("Base 2", "Base 3", "Base 4"), revisions);
		assertEquals("Base 5", readName(primary));
		Files.writeString(primary, "");
		assertEquals("Base 4", readName(primary));
		assertEquals("unrelated", Files.readString(other));
	}

	@Test void pruningStopsAfterThreeDistinctReadableCopiesAndKeepsTheOnlyRecoveryCandidate() throws IOException {
		Path backups = Files.createDirectories(directory.resolve("backups"));
		List<String> contents = List.of("old", "older", "1", "2", "2", "damaged", "3");
		for (int i = 0; i < contents.size(); i++) {
			Path file = backups.resolve("minecraft_overworld.2026-01-01_00-00-00-" + i + ".json");
			Files.writeString(file, contents.get(i));
			Files.setLastModifiedTime(file, FileTime.fromMillis(1_700_000_000_000L + i * 1000L));
		}
		Set<Path> checked = new HashSet<>();
		WaypointBackupStore.pruneBackups(primary, path -> {
			checked.add(path);
			return !path.getFileName().toString().endsWith("-5.json");
		});
		assertEquals(5, checked.size());
		List<Path> kept = WaypointBackupStore.newestFirst(primary);
		assertEquals(3, kept.size());
		for (int i = 0; i < kept.size(); i++) assertEquals(Integer.toString(3 - i), Files.readString(kept.get(i)));
		WaypointBackupStore.pruneBackups(primary, path -> false);
		assertEquals(kept, WaypointBackupStore.newestFirst(primary));
	}

	@Test void checkedUpdatesDistinguishNewUnreadableAndUnwritableDestinations() throws IOException {
		var dimension = WaypointStorage.DimensionKey.NETHER;
		String world = "Copy target";
		Path path = WaypointStorage.getPath(world, dimension);
		WaypointStorage.LoadResult fresh = WaypointStorage.loadForUpdate(world, dimension);
		assertNotNull(fresh);
		assertTrue(fresh.waypoints().isEmpty());
		fresh.waypoints().add(new Waypoint("point", BlockPos.ZERO, "Home", 0, "stone", false, Waypoint.Type.NORMAL));
		Path blocker = Files.createDirectories(path.resolveSibling(path.getFileName() + ".tmp"));
		assertFalse(WaypointStorage.trySaveDimension(world, dimension, fresh));
		assertFalse(Files.exists(path));
		Files.delete(blocker);
		assertTrue(WaypointStorage.trySaveDimension(world, dimension, fresh));
		assertEquals("Home", readName(path));
		Files.writeString(path, "{");
		assertNull(WaypointStorage.loadForUpdate(world, dimension));
		assertEquals("{", Files.readString(path));
		Files.writeString(path.resolveSibling(path.getFileName() + ".bak"), snapshot("Backup").toString());
		assertEquals("Backup", WaypointStorage.loadForUpdate(world, dimension).waypoints().get(0).getName());
	}

	@Test void backupValidationRechecksContentsEvenWhenSizeAndTimestampAreUnchanged() throws IOException {
		String valid = snapshot("Mine").toString();
		Files.writeString(primary, valid);
		FileTime time = Files.getLastModifiedTime(primary);
		assertTrue(WaypointSaveValidation.validateStaged(primary));
		assertTrue(WaypointSaveValidation.isLoadable(primary));
		Path backup = directory.resolve("old.json");
		Files.copy(primary, backup);
		assertTrue(WaypointSaveValidation.isLoadable(backup));
		Files.writeString(primary, " ".repeat(valid.length()));
		Files.setLastModifiedTime(primary, time);
		assertEquals(Files.size(backup), Files.size(primary));
		assertFalse(WaypointSaveValidation.isLoadable(primary));
		assertTrue(WaypointSaveValidation.isLoadable(backup));
		Files.writeString(primary, valid);
		assertTrue(WaypointSaveValidation.isLoadable(primary));
	}

	@Test void invalidNewOutputLeavesCurrentFileAndBackupsAlone() throws IOException {
		WaypointStorageWriter.write(primary, snapshot("Farm"));
		WaypointStorageWriter.write(primary, snapshot("Village"));
		List<Path> backups = WaypointBackupStore.newestFirst(primary);
		byte[] saved = Files.readAllBytes(primary);
		JsonObject duplicate = snapshot("Duplicate");
		duplicate.getAsJsonArray("items").add(duplicate.getAsJsonArray("items").get(0).deepCopy());
		assertFalse(WaypointStorageWriter.write(primary, duplicate));
		assertArrayEquals(saved, Files.readAllBytes(primary));
		assertEquals(backups, WaypointBackupStore.newestFirst(primary));
		assertEquals("Farm", readName(backups.get(0)));
		assertFalse(Files.exists(directory.resolve("minecraft_overworld.json.tmp")));
	}

	private static JsonObject snapshot(String name) {
		Waypoint point = new Waypoint("home", new BlockPos(-10, 64, 12), name, 0xFFAA88, "minecraft:stone", false, Waypoint.Type.NORMAL);
		return WaypointStorageSerializer.buildRoot(List.of(point), Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), List.of());
	}

	private static String readName(Path path) {
		WaypointStorage.LoadResult loaded = WaypointStorage.tryLoadWithBackups(path);
		assertNotNull(loaded);
		assertEquals(1, loaded.waypoints().size());
		return loaded.waypoints().get(0).getName();
	}
}
