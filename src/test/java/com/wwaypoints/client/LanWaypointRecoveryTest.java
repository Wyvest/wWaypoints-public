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

import static org.junit.jupiter.api.Assertions.*;

class LanWaypointRecoveryTest {
	@TempDir Path directory;

	@BeforeEach void setUp() { ModPaths.setGameDirOverrideForTests(directory); }
	@AfterEach void tearDown() {
		WaypointStorage.flushPendingSaves();
		WaypointStorage.clearActiveLocation();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test void recoveredSaveLoadsMissingPrimariesFromBackupsInAllDimensions() throws Exception {
		String old = "192.168.1.2_51234";
		Path oldDirectory = ModPaths.worldDir(ModPaths.WorldKind.SERVER, old);
		Files.createDirectories(oldDirectory.resolve("backups"));
		WaypointManager manager = new WaypointManager();
		Waypoint point = manager.createWaypointWithId("saved-point", new BlockPos(12, 70, 34), "Home", 123,
			"stone", false, Waypoint.Type.NORMAL);
		String json = WaypointStorageSerializer.buildLegacyRoot(List.of(point), Map.of(), Map.of(), Map.of()).toString();
		Files.writeString(oldDirectory.resolve("minecraft_overworld.json.bak"), json);
		Files.writeString(oldDirectory.resolve("backups/minecraft_the_nether.2026-09-13_12-00-00.json"), json);
		Files.writeString(oldDirectory.resolve("custom_moon.json.bak"), json);
		Files.writeString(oldDirectory.resolve("custom_older.json.pre-v11.bak"), json);
		String recovered = LanWorldProfileStore.useExisting("friend-world", old);
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, recovered));
		for (String dimension : List.of("minecraft:overworld", "minecraft:the_nether", "custom:moon", "custom:older")) {
			var loaded = WaypointStorage.loadByDimensionId(recovered, dimension);
			assertEquals(1, loaded.waypoints().size(), dimension);
			assertEquals("saved-point", loaded.waypoints().get(0).getId());
			assertEquals("Home", loaded.waypoints().get(0).getName());
		}
		assertEquals(json, Files.readString(oldDirectory.resolve("minecraft_overworld.json.bak")));
		assertFalse(Files.exists(oldDirectory.resolve("minecraft_overworld.json")));
	}
}
