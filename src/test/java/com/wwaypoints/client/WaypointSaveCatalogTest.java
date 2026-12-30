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
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class WaypointSaveCatalogTest {
	@TempDir Path directory;
	private WaypointStorage.WorldLocation previousLocation;

	@BeforeEach void setUp() {
		ModPaths.setGameDirOverrideForTests(directory);
		previousLocation = WaypointStorage.getActiveLocation();
	}

	@AfterEach void tearDown() {
		WaypointStorage.setActiveLocation(previousLocation);
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test void inventoriesActualServerSingleplayerAndRealmDataWithoutMinecraftLists() throws Exception {
		for (ModPaths.WorldKind kind : ModPaths.WorldKind.values()) write(modern(kind, "same-name").resolve("minecraft_overworld.json"), empty());
		write(modern(ModPaths.WorldKind.SERVER, "192.168.1.9_50123").resolve("minecraft_overworld.json"), empty());
		List<WaypointSaveCatalog.Save> saves = WaypointSaveCatalog.list();
		assertEquals(4, saves.size());
		assertEquals(3, saves.stream().filter(save -> save.worldId().equals("same-name")).map(WaypointSaveCatalog.Save::kind).distinct().count());
		assertTrue(saves.stream().allMatch(save -> save.waypointCount() == 0));
		assertFalse(Files.exists(directory.resolve("saves")));
		assertFalse(Files.exists(directory.resolve("servers.dat")));
	}

	@Test void countsAndExportsCustomDimensionsAndCompactClumpsWithoutChangingActiveStorage() throws Exception {
		WaypointStorage.WorldLocation active = new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, "active");
		WaypointStorage.setActiveLocation(active);
		Path folder = modern(ModPaths.WorldKind.SERVER, "unlisted");
		JsonObject compact = compact();
		assertEquals(11, compact.get("format").getAsInt());
		write(folder.resolve("minecraft_overworld.json"), compact);
		write(folder.resolve("custom_moon.json"), empty());
		write(folder.resolve("another_deep_dimension.json"), empty());
		WaypointSaveCatalog.Save save = WaypointSaveCatalog.list().get(0);
		assertEquals(2, save.waypointCount());
		JsonObject envelope = WaypointSaveCatalog.export(save);
		assertEquals("unlisted", envelope.get("worldId").getAsString());
		JsonObject dimensions = envelope.getAsJsonObject("dimensions");
		assertEquals(Set.of("minecraft:overworld", "custom:moon", "another:deep_dimension"), dimensions.keySet());
		var loaded = WaypointStorageV10Reader.loadV10(dimensions.getAsJsonObject("minecraft:overworld"));
		assertEquals(2, loaded.waypoints().size());
		assertEquals(2, loaded.clumpsById().get("clump").size());
		assertSame(active, WaypointStorage.getActiveLocation());
		assertEquals(compact.toString(), Files.readString(folder.resolve("minecraft_overworld.json")));
	}

	@Test void listsEveryLegacyLayoutAndBackupOnlyDimension() throws Exception {
		write(ModPaths.worldsDir().resolve("sp_deleted-world/overworld.json"), empty());
		write(ModPaths.baseDir().resolve("old-server/nether.json.bak"), empty());
		write(ModPaths.baseDir().resolve("flat-server.json.bak"), empty());
		write(ModPaths.baseDir().resolve("backups/flat-timestamp.2026-09-13_12-00-00.json"), empty());
		write(modern(ModPaths.WorldKind.REALM, "backup-realm").resolve("backups/custom_moon.2026-09-13_12-00-00.json"), empty());
		write(modern(ModPaths.WorldKind.SERVER, "pre-v11").resolve("minecraft_overworld.json.pre-v11.bak"), empty());
		var saves = WaypointSaveCatalog.list();
		assertEquals(6, saves.size());
		var singleplayer = saves.stream().filter(save -> save.worldId().equals("sp_deleted-world")).findFirst().orElseThrow();
		assertEquals(ModPaths.WorldKind.SINGLEPLAYER, singleplayer.kind());
		assertTrue(singleplayer.subtitle().contains("Legacy"));
		var flat = saves.stream().filter(save -> save.worldId().equals("flat-server")).findFirst().orElseThrow();
		assertEquals(ModPaths.baseDir().resolve("flat-server.json").toAbsolutePath(), flat.directory());
		assertTrue(WaypointSaveCatalog.export(flat).getAsJsonObject("dimensions").has("minecraft:overworld"));
		assertFalse(Files.exists(flat.directory()));
	}

	@Test void excludesSettingsArchivesAndUnrecognizedFilesAndUsesDisplayMetadata() throws Exception {
		write(ModPaths.configDir().resolve("minecraft_overworld.json"), empty());
		write(ModPaths.baseDir().resolve("wwaypoints_label_presets.json"), empty());
		write(ModPaths.baseDir().resolve("Deleted Saves/old/minecraft_overworld.json"), empty());
		write(modern(ModPaths.WorldKind.SERVER, "noise").resolve("settings.json"), empty());
		write(modern(ModPaths.WorldKind.SERVER, "wrong-schema").resolve("minecraft_overworld.json"),
			"{\"schema\":\"wwaypoints.templates\",\"items\":[]}");
		Path labeled = modern(ModPaths.WorldKind.SERVER, "lan_01234567-0123-0123-0123-0123456789ab");
		write(labeled.resolve("minecraft_overworld.json"), empty());
		write(labeled.resolve("lan-profile.meta"), "{\"name\":\"Alex's World\"}");
		assertEquals(1, WaypointSaveCatalog.list().size());
		assertEquals("Alex's World", WaypointSaveCatalog.list().get(0).title());
	}

	@Test void exportRejectsForgedOutsidePathsAndKinds() throws Exception {
		Path source = modern(ModPaths.WorldKind.SERVER, "normal");
		write(source.resolve("minecraft_overworld.json"), empty());
		var legitimate = WaypointSaveCatalog.list().get(0);
		WaypointSaveCatalog.validate(legitimate);
		assertThrows(IOException.class, () -> WaypointSaveCatalog.export(new WaypointSaveCatalog.Save(
			ModPaths.WorldKind.REALM, legitimate.worldId(), source, "", "", 0)));
		Path outside = directory.resolve("outside");
		write(outside.resolve("minecraft_overworld.json"), empty());
		assertThrows(IOException.class, () -> WaypointSaveCatalog.export(new WaypointSaveCatalog.Save(
			ModPaths.WorldKind.SERVER, "outside", outside, "", "", 0)));
	}

	@Test void doesNotFollowSymlinkedSaveOrBackup() throws Exception {
		Path source = modern(ModPaths.WorldKind.SERVER, "safe");
		write(source.resolve("minecraft_overworld.json"), empty());
		Path link = source.resolveSibling("linked");
		try { Files.createSymbolicLink(link, source); }
		catch (IOException | UnsupportedOperationException | SecurityException unavailable) {
			assumeTrue(false, "Symbolic link creation unavailable on this host");
		}
		assertEquals(1, WaypointSaveCatalog.list().size());
		assertThrows(IOException.class, () -> WaypointSaveCatalog.export(new WaypointSaveCatalog.Save(
			ModPaths.WorldKind.SERVER, "linked", link, "", "", 0)));
		var save = WaypointSaveCatalog.list().get(0);
		Files.createSymbolicLink(source.resolve("minecraft_overworld.json.bak"), source.resolve("minecraft_overworld.json"));
		assertTrue(WaypointSaveCatalog.list().isEmpty());
		assertThrows(IOException.class, () -> WaypointSaveCatalog.export(save));
	}

	@Test void exportNamesDimensionsThatCouldNotBeReadAndKeepsTheRest() throws Exception {
		Path folder = modern(ModPaths.WorldKind.SERVER, "damaged");
		write(folder.resolve("minecraft_overworld.json"), compact());
		write(folder.resolve("minecraft_the_nether.json"), "{\"format\":10,\"items\":[");
		write(folder.resolve("custom_moon.json"), "{\"format\":10,\"items\":[false]}");
		write(folder.resolve("minecraft_the_end.json"), "broken");
		write(folder.resolve("minecraft_the_end.json.bak"), empty());
		JsonObject envelope = WaypointSaveCatalog.export(WaypointSaveCatalog.list().get(0));
		assertEquals(Set.of("minecraft:overworld", "minecraft:the_end"), envelope.getAsJsonObject("dimensions").keySet());
		assertEquals("[\"custom:moon\",\"minecraft:the_nether\"]", envelope.get(WaypointSaveCatalog.UNREADABLE_DIMENSIONS).toString());
	}

	@Test void readableSavesAndForeignFilesInOldFoldersAreNotReportedAsDamaged() throws Exception {
		write(modern(ModPaths.WorldKind.SERVER, "fine").resolve("minecraft_overworld.json"), empty());
		Path old = ModPaths.baseDir().resolve("old-server");
		write(old.resolve("overworld.json"), empty());
		write(old.resolve("other_mod.json"), "{\"setting\":true}");
		var saves = WaypointSaveCatalog.list();
		assertEquals(2, saves.size());
		for (var save : saves) assertFalse(WaypointSaveCatalog.export(save).has(WaypointSaveCatalog.UNREADABLE_DIMENSIONS));
	}

	private Path modern(ModPaths.WorldKind kind, String name) { return ModPaths.worldDir(kind, name); }
	private void write(Path path, JsonObject value) throws IOException { write(path, value.toString()); }
	private void write(Path path, String value) throws IOException {
		Files.createDirectories(path.getParent());
		Files.writeString(path, value);
	}
	private static JsonObject empty() { return WaypointStorageSerializer.buildLegacyRoot(List.of(), Map.of(), Map.of(), Map.of()); }
	private static JsonObject compact() {
		WaypointManager manager = new WaypointManager();
		Waypoint clump = manager.createWaypointWithId("clump", BlockPos.ZERO, "Clump", 123, "stone", false, Waypoint.Type.CLUMP);
		Waypoint normal = manager.createWaypointWithId("normal", new BlockPos(4, 0, 0), "Normal", 456, "stone", false, Waypoint.Type.NORMAL);
		ClumpData data = new ClumpData("clump");
		data.putMember(new ClumpData.Member(BlockPos.ZERO, "", 123, "stone"));
		data.putMember(new ClumpData.Member(new BlockPos(1, 0, 0), "", 123, "stone"));
		return WaypointStorageSerializer.buildRoot(List.of(clump, normal), Map.of("clump", data), Map.of(), Map.of(), Set.of(), Set.of(), List.of());
	}
}
