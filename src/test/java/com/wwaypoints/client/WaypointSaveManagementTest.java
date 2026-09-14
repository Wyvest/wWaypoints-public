package com.wwaypoints.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WaypointSaveManagementTest {
	@TempDir Path directory;
	@BeforeEach void setUp() { ModPaths.setGameDirOverrideForTests(directory); }
	@AfterEach void tearDown() { ModPaths.setGameDirOverrideForTests(null); }

	@Test void renameChangesOnlyLabelAndPreservesPathAndExport() throws Exception {
		Path source = ModPaths.worldDir(ModPaths.WorldKind.SERVER, "old-lan-address");
		write(source.resolve("minecraft_overworld.json"));
		var save = find("old-lan-address");
		var before = WaypointSaveCatalog.export(save);
		WaypointSaveManagement.rename(save, "My LAN world");
		var renamed = find("old-lan-address");
		assertEquals("My LAN world", renamed.title());
		assertEquals(save.directory(), renamed.directory());
		assertEquals(before, WaypointSaveCatalog.export(renamed));
		assertTrue(Files.isDirectory(source));
		assertFalse(Files.exists(source.resolveSibling("My LAN world")));
	}

	@Test void folderArchiveDisappearsFromCatalogAndRetainsAllDimensionBackups() throws Exception {
		Path source = ModPaths.worldDir(ModPaths.WorldKind.SINGLEPLAYER, "deleted-world");
		List<String> files = List.of("minecraft_overworld.json", "minecraft_the_nether.json.bak",
			"custom_moon.json.pre-v11.bak", "backups/minecraft_overworld.2026-09-13_12-00-00.json");
		for (String file : files) write(source.resolve(file));
		Path other = ModPaths.worldDir(ModPaths.WorldKind.REALM, "other-world");
		write(other.resolve("minecraft_overworld.json"));
		Path archive = WaypointSaveManagement.archive(find("deleted-world"), other);
		assertFalse(Files.exists(source));
		for (String file : files) assertEquals("{\"format\":10,\"items\":[]}", Files.readString(archive.resolve("deleted-world").resolve(file)));
		assertEquals(List.of("other-world"), WaypointSaveCatalog.list().stream().map(WaypointSaveCatalog.Save::worldId).toList());
		assertTrue(Files.exists(other.resolve("minecraft_overworld.json")));
	}

	@Test void flatArchiveRetainsBackupsWithoutTakingDottedSiblingSaveBackups() throws Exception {
		Path source = ModPaths.baseDir().resolve("server.json");
		write(source);
		write(source.resolveSibling("server.json.bak"));
		write(source.resolveSibling("server.json.pre-v11.bak"));
		Path ownBackup = ModPaths.baseDir().resolve("backups/server.2026-09-13_12-00-00.json");
		Path siblingBackup = ModPaths.baseDir().resolve("backups/server.other.2026-09-13_12-00-00.json");
		write(ownBackup);
		write(siblingBackup);
		Path archive = WaypointSaveManagement.archive(find("server"), null);
		assertFalse(Files.exists(source));
		assertFalse(Files.exists(ownBackup));
		assertTrue(Files.exists(archive.resolve("server.json")));
		assertTrue(Files.exists(archive.resolve("server.json.bak")));
		assertTrue(Files.exists(archive.resolve("server.json.pre-v11.bak")));
		assertTrue(Files.exists(archive.resolve("backups").resolve(ownBackup.getFileName())));
		assertTrue(Files.exists(siblingBackup));
		assertEquals(List.of("server.other"), WaypointSaveCatalog.list().stream().map(WaypointSaveCatalog.Save::worldId).toList());
	}

	@Test void activeSaveAndTraversalAreRejectedWithoutMovingData() throws Exception {
		Path source = ModPaths.worldDir(ModPaths.WorldKind.SERVER, "active");
		write(source.resolve("minecraft_overworld.json"));
		var save = find("active");
		assertThrows(IOException.class, () -> WaypointSaveManagement.archive(save, source));
		Path outside = directory.resolve("outside");
		write(outside.resolve("minecraft_overworld.json"));
		var forged = new WaypointSaveCatalog.Save(ModPaths.WorldKind.SERVER, "outside",
			ModPaths.baseDir().resolve("../outside"), "", "", 0);
		assertThrows(IOException.class, () -> WaypointSaveManagement.archive(forged, null));
		assertThrows(IOException.class, () -> WaypointSaveManagement.rename(forged, "Renamed"));
		assertTrue(Files.exists(source.resolve("minecraft_overworld.json")));
		assertTrue(Files.exists(outside.resolve("minecraft_overworld.json")));
	}

	private WaypointSaveCatalog.Save find(String id) throws IOException {
		return WaypointSaveCatalog.list().stream().filter(save -> save.worldId().equals(id)).findFirst().orElseThrow();
	}
	private void write(Path path) throws IOException {
		Files.createDirectories(path.getParent());
		Files.writeString(path, "{\"format\":10,\"items\":[]}");
	}
}
