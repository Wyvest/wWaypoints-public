package com.wwaypoints.client.screen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointStorage;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WaypointWorldCopySafetyTest {
	private static final String TARGET = "minecraft:the_nether";
	private final WaypointStorage.WorldLocation previous = WaypointStorage.getActiveLocation();
	private final String previousDimension = WaypointsClient.getActiveDimensionId();
	@TempDir Path directory;
	private Field dimension;
	private Path destination;
	private UndoHistory before;

	@BeforeEach
	void prepare() throws Exception {
		dimension = WaypointsClient.class.getDeclaredField("activeDimensionId");
		dimension.setAccessible(true);
		ModPaths.setGameDirOverrideForTests(directory);
		WaypointStorage.setLegacyColorLabelsOverrideForTests(false);
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "Copy test"));
		dimension.set(null, TARGET);
		before = WaypointUndoHistoryStore.current();
		dimension.set(null, "minecraft:overworld");
		destination = WaypointStorage.getPathForDimensionId(WaypointsClient.getCurrentWorldId(), TARGET);
		Files.createDirectories(destination.getParent());
	}

	@AfterEach
	void restore() throws Exception {
		WaypointStorage.flushPendingSaves();
		WaypointUndoHistoryStore.invalidateDimension(TARGET);
		dimension.set(null, previousDimension);
		WaypointStorage.setActiveLocation(previous);
		WaypointStorage.setLegacyColorLabelsOverrideForTests(null);
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void mergeUsesLatestQueuedSaveAndRetiresOnlyTheChangedDimension() throws Exception {
		Waypoint old = new Waypoint("old", new BlockPos(1, 64, 2), "Mine", 0x334455, "minecraft:stone", false, Waypoint.Type.NORMAL);
		WaypointStorage.saveByDimensionIdAsync(WaypointsClient.getCurrentWorldId(), TARGET, List.of(old), Map.of(), Map.of(), Map.of(),
			Set.of(), Set.of(), List.of());
		assertEquals(0, mergeAt(1));
		assertTrue(Files.isRegularFile(destination));
		assertFalse(Files.exists(destination.resolveSibling(destination.getFileName() + ".bak")));
		dimension.set(null, TARGET);
		assertSame(before, WaypointUndoHistoryStore.current());
		dimension.set(null, "minecraft:overworld");
		assertEquals(1, mergeAt(4));
		var data = WaypointStorage.loadByDimensionId(WaypointsClient.getCurrentWorldId(), TARGET);
		assertEquals(2, data.waypoints().size());
		assertTrue(data.waypoints().stream().anyMatch(w -> w.getId().equals("old") && w.getName().equals("Mine")));
		dimension.set(null, TARGET);
		assertNotSame(before, WaypointUndoHistoryStore.current());
	}

	@Test
	void malformedSourceOrDestinationLeavesFilesAndUndoAlone() throws Exception {
		String bad = "{\"items\":false}";
		Files.writeString(destination, bad);
		assertEquals(-1, mergeAt(2));
		assertEquals(-1, ImportExportDataService.applyImportSingleWorldOverrideCurrent(source(bad)));
		assertEquals(bad, Files.readString(destination));
		dimension.set(null, TARGET);
		assertSame(before, WaypointUndoHistoryStore.current());
	}

	@Test
	void replacementRejectsCollidingDestinationsBeforeWritingAnyDimension() throws Exception {
		String original = "{\"waypoints\":[{\"id\":\"mine\",\"x\":4,\"y\":64,\"z\":2}]}";
		Files.writeString(destination, original);
		for (String alias : List.of("minecraft:nether", "my:mod_moon_base")) {
			JsonObject world = source("{\"waypoints\":[]}");
			JsonObject dims = world.getAsJsonObject("dimensions");
			if (alias.startsWith("my:")) dims.add("my_mod:moon/base", JsonParser.parseString(original));
			dims.add(alias, JsonParser.parseString(original));
			assertEquals(-1, ImportExportDataService.applyImportSingleWorldOverrideCurrent(world), alias);
			assertEquals(original, Files.readString(destination));
			assertFalse(Files.exists(destination.resolveSibling(destination.getFileName() + ".bak")));
		}
		dimension.set(null, TARGET);
		assertSame(before, WaypointUndoHistoryStore.current());
	}

	@Test
	void explicitEmptyReplacementStillClearsTheDestination() throws Exception {
		Files.writeString(destination, "{\"waypoints\":[{\"id\":\"a\",\"x\":4,\"y\":5,\"z\":6}]}");
		assertEquals(0, ImportExportDataService.applyImportSingleWorldOverrideCurrent(source("{\"waypoints\":[]}")));
		assertTrue(JsonParser.parseString(Files.readString(destination)).getAsJsonObject().getAsJsonArray("items").isEmpty());
		dimension.set(null, TARGET);
		assertNotSame(before, WaypointUndoHistoryStore.current());
	}

	@Test
	void catalogAliasesRefreshTheActiveFileAndRetireOnlyItsHistories() throws Exception {
		String liveId = "my_mod:moon/base";
		String catalogId = "my:mod_moon_base";
		try {
			String world = WaypointsClient.getCurrentWorldId();
			Path copied = WaypointStorage.getPathForDimensionId(world, catalogId);
			dimension.set(null, catalogId);
			var oldCatalog = WaypointUndoHistoryStore.current();
			dimension.set(null, liveId);
			var oldLive = WaypointUndoHistoryStore.current();
			assertNotSame(oldLive, oldCatalog);
			assertEquals(copied, WaypointStorage.getPathForDimensionId(world, liveId));
			assertTrue(ImportExportDataService.invalidateCopiedDimension(catalogId));
			assertNotSame(oldLive, WaypointUndoHistoryStore.current());
			dimension.set(null, catalogId);
			assertNotSame(oldCatalog, WaypointUndoHistoryStore.current());
			dimension.set(null, TARGET);
			assertSame(before, WaypointUndoHistoryStore.current());
		} finally {
			WaypointUndoHistoryStore.invalidateDimension(liveId);
			WaypointUndoHistoryStore.invalidateDimension(catalogId);
		}
	}

	@Test
	void explicitReplacementCanRepairAnUnreadableDestinationAfterPreservingItsBytes() throws Exception {
		Path backup = destination.resolveSibling(destination.getFileName() + ".bak");
		byte[] damaged = { '{', '"', 'x', (byte) 0xC3 };
		Files.write(destination, damaged);
		assertEquals(-1, mergeAt(8));
		assertArrayEquals(damaged, Files.readAllBytes(destination));
		assertFalse(Files.exists(backup));

		var replacement = source("{\"waypoints\":[{\"id\":\"safe\",\"name\":\"Home\",\"x\":4,\"y\":64,\"z\":2}]}");
		assertEquals(1, ImportExportDataService.applyImportSingleWorldOverrideCurrent(replacement));
		assertArrayEquals(damaged, Files.readAllBytes(backup));
		var loaded = WaypointStorage.loadByDimensionId(WaypointsClient.getCurrentWorldId(), TARGET);
		assertEquals("Home", loaded.waypoints().get(0).getName());
	}

	@Test
	void explicitReplacementKeepsAReadableBackupOfACorruptPrimary() throws Exception {
		Path bak = destination.resolveSibling(destination.getFileName() + ".bak");
		String good = "{\"waypoints\":[{\"id\":\"safe\",\"name\":\"Camp\",\"x\":4,\"y\":64,\"z\":2}]}";
		Files.writeString(bak, good);
		Files.writeString(destination, "{invalid");
		assertEquals(0, ImportExportDataService.applyImportSingleWorldOverrideCurrent(source("{\"waypoints\":[]}")));
		assertEquals(good, Files.readString(bak));
		assertTrue(WaypointStorage.loadByDimensionId(WaypointsClient.getCurrentWorldId(), TARGET).waypoints().isEmpty());
	}

	@Test
	void mergingIntoABackupOnlyDimensionKeepsTheRecoveredRows() throws Exception {
		Path bak = destination.resolveSibling(destination.getFileName() + ".bak");
		String raw = "{\"waypoints\":[{\"id\":\"old\",\"name\":\"Mine\",\"x\":4,\"y\":64,\"z\":2}]}";
		Files.writeString(bak, raw);
		var world = WaypointsClient.getCurrentWorldId();
		assertEquals(1, WaypointStorage.loadByDimensionId(world, TARGET).waypoints().size());
		assertEquals(1, mergeAt(8));
		var rows = WaypointStorage.loadByDimensionId(world, TARGET).waypoints();
		assertEquals(2, rows.size());
		assertTrue(rows.stream().anyMatch(w -> w.getId().equals("old") && w.getName().equals("Mine")));
		assertEquals(raw, Files.readString(bak));
	}

	@Test
	void aMissingModdedDimensionDoesNotInheritTheOldOverworld() throws Exception {
		String world = WaypointsClient.getCurrentWorldId();
		Path flat = ModPaths.baseDir().resolve(world + ".json");
		Files.writeString(flat, "{\"waypoints\":[{\"id\":\"old\",\"name\":\"Mine\",\"x\":4,\"y\":64,\"z\":2}]}");
		assertEquals(1, ImportExportDataService.readExistingDimensionJson(world, "minecraft:overworld").getAsJsonArray("waypoints").size());
		assertEquals(0, ImportExportDataService.readExistingDimensionJson(world, "mod:moon").getAsJsonArray("waypoints").size());
	}

	@Test
	void aStoppedImportNamesWhatWasAndWasNotImported() throws Exception {
		dimension.set(null, "mod:moon");
		String row = "{\"waypoints\":[{\"id\":\"a\",\"x\":4,\"y\":64,\"z\":2}]}";
		JsonObject world = JsonParser.parseString("{\"dimensions\":{\"minecraft:overworld\":" + row + ",\"" + TARGET + "\":" + row
			+ ",\"minecraft:the_end\":" + row + "}}").getAsJsonObject();
		Files.writeString(destination, "{invalid");
		var report = new WorldCopyReport(world);

		int added = ImportExportDataService.applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.KEEP_CURRENT, report);

		assertEquals(-1, added);
		assertEquals("Not imported: Nether, End. Imported: Overworld.", report.status(added));
		assertEquals(1, WaypointStorage.loadByDimensionId(WaypointsClient.getCurrentWorldId(), "minecraft:overworld").waypoints().size());

		// Nothing new to write before the same failure: nothing was imported this time.
		report = new WorldCopyReport(world);
		assertEquals("Import failed.", report.status(
			ImportExportDataService.applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.KEEP_CURRENT, report)));
	}

	@Test
	void aStoppedReplacementNamesWhatWasAndWasNotImported() throws Exception {
		dimension.set(null, "mod:moon");
		JsonObject world = JsonParser.parseString("{\"dimensions\":{\"minecraft:overworld\":{\"waypoints\":[]},\"" + TARGET
			+ "\":{\"waypoints\":[]}}}").getAsJsonObject();
		// A folder in place of the save cannot be replaced on any system.
		Files.createDirectories(destination.resolve("in-the-way"));
		var report = new WorldCopyReport(world);

		int replaced = ImportExportDataService.applyImportSingleWorldOverrideCurrent(world, report);

		assertEquals("Not imported: Nether. Imported: Overworld.", report.status(replaced));
	}

	@Test
	void unreadableDimensionsAreNamedWhileTheReadableOnesAreImported() throws Exception {
		dimension.set(null, "mod:moon");
		JsonObject world = source("{\"waypoints\":[{\"id\":\"a\",\"x\":4,\"y\":64,\"z\":2}]}");
		world.add(com.wwaypoints.client.WaypointSaveCatalog.UNREADABLE_DIMENSIONS, JsonParser.parseString("[\"minecraft:the_end\",\"mod:moon\"]"));
		var report = new WorldCopyReport(world);

		int added = ImportExportDataService.applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.KEEP_CURRENT, report);

		assertEquals("Import complete (1 waypoint). Could not read: End, mod:moon.", report.status(added));
		assertEquals(1, WaypointStorage.loadByDimensionId(WaypointsClient.getCurrentWorldId(), TARGET).waypoints().size());
	}

	@Test
	void completeAndFailedImportsKeepTheirMessages() {
		var report = new WorldCopyReport(source("{\"waypoints\":[]}"));
		assertEquals("Import failed.", report.status(-1));
		report.imported(TARGET);
		assertEquals("Import complete (0 waypoints).", report.status(0));
		assertEquals("Import complete (1 waypoint).", report.status(1));
		assertEquals("Import complete (2 waypoints).", report.status(2));
	}

	private int mergeAt(int x) {
		JsonObject source = source("{\"waypoints\":[{\"id\":\"source\",\"x\":" + x + ",\"y\":64,\"z\":2}]}");
		return ImportExportDataService.applyImportSingleWorldAddToCurrent(source, MergeConflictPolicy.KEEP_CURRENT);
	}

	private static JsonObject source(String data) {
		return JsonParser.parseString("{\"dimensions\":{\"" + TARGET + "\":" + data + "}}").getAsJsonObject();
	}
}
