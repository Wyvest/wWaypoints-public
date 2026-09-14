package com.wwaypoints.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class WaypointSaveLabelsTest {
	@TempDir Path directory;
	@BeforeEach void setUp() { ModPaths.setGameDirOverrideForTests(directory); }
	@AfterEach void tearDown() { ModPaths.setGameDirOverrideForTests(null); }

	@Test void labelsAreSeparateForSameNameKindsAndFlatSources() throws Exception {
		Path server = ModPaths.worldDir(ModPaths.WorldKind.SERVER, "same");
		Path singleplayer = ModPaths.worldDir(ModPaths.WorldKind.SINGLEPLAYER, "same");
		Path flat = ModPaths.baseDir().resolve("same.json");
		WaypointSaveLabels.rename(server, " Server name ");
		WaypointSaveLabels.rename(singleplayer, "World name");
		WaypointSaveLabels.rename(flat, "Old save");
		assertEquals("Server name", WaypointSaveLabels.title(server, "fallback"));
		assertEquals("World name", WaypointSaveLabels.title(singleplayer, "fallback"));
		assertEquals("Old save", WaypointSaveLabels.title(flat, "fallback"));
		assertFalse(Files.exists(flat));
	}

	@Test void invalidLabelsAndOutsidePathsLeaveExistingLabelsUnchanged() throws Exception {
		Path source = ModPaths.worldDir(ModPaths.WorldKind.SERVER, "world");
		WaypointSaveLabels.rename(source, "Original");
		for (String invalid : new String[]{"", " ", "A".repeat(129), "line\nbreak"}) {
			assertThrows(IOException.class, () -> WaypointSaveLabels.rename(source, invalid));
		}
		assertThrows(IOException.class, () -> WaypointSaveLabels.rename(ModPaths.baseDir().resolve("../outside"), "Invalid"));
		assertEquals("Original", WaypointSaveLabels.title(source, "fallback"));
	}

	@Test void recoveredLabelBackupRemainsValidAfterSubsequentRename() throws Exception {
		Path source = ModPaths.worldDir(ModPaths.WorldKind.SERVER, "world");
		WaypointSaveLabels.rename(source, "First");
		WaypointSaveLabels.rename(source, "Second");
		Files.writeString(metadata(), "{broken");
		assertEquals("First", WaypointSaveLabels.title(source, "fallback"));
		WaypointSaveLabels.rename(source, "Third");
		Files.writeString(metadata(), "{broken-again");
		assertEquals("First", WaypointSaveLabels.title(source, "fallback"));
	}

	@Test void corruptLabelsFallBackButCannotBeSilentlyOverwritten() throws Exception {
		Files.createDirectories(metadata().getParent());
		Files.writeString(metadata(), "{broken");
		Path source = ModPaths.baseDir().resolve("world.json");
		assertEquals("fallback", WaypointSaveLabels.title(source, "fallback"));
		assertThrows(IOException.class, () -> WaypointSaveLabels.rename(source, "Name"));
		assertEquals("{broken", Files.readString(metadata()));
	}

	@Test void metadataSymlinkCannotRedirectWrites() throws Exception {
		Files.createDirectories(metadata().getParent());
		Path outside = directory.resolve("outside.txt");
		Files.writeString(outside, "untouched");
		try { Files.createSymbolicLink(metadata().resolveSibling("world-save-labels.json.tmp"), outside); }
		catch (IOException | UnsupportedOperationException | SecurityException unavailable) {
			assumeTrue(false, "Symbolic link creation unavailable on this host");
		}
		assertThrows(IOException.class, () -> WaypointSaveLabels.rename(ModPaths.baseDir().resolve("world.json"), "Name"));
		assertEquals("untouched", Files.readString(outside));
	}

	private Path metadata() { return ModPaths.configDir().resolve("world-save-labels.json"); }
}
