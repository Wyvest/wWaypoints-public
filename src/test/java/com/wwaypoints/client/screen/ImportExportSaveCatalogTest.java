package com.wwaypoints.client.screen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.WaypointStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ImportExportSaveCatalogTest {
	@TempDir Path directory;

	@Test void allWorldsExportsActualModernLegacyAndUnlistedLanSavesWhileAnotherWorldIsActive() throws Exception {
		var previous = WaypointStorage.getActiveLocation();
		ModPaths.setGameDirOverrideForTests(directory);
		var active = new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, "unrelated-active-world");
		WaypointStorage.setActiveLocation(active);
		try {
			write(ModPaths.worldDir(ModPaths.WorldKind.SINGLEPLAYER, "deleted-minecraft-save").resolve("minecraft_overworld.json"), "modern", 101);
			write(ModPaths.worldDir(ModPaths.WorldKind.SERVER, "192.168.1.8_50123").resolve("minecraft_overworld.json"), "lan", 202);
			Path legacy = ModPaths.baseDir().resolve("old-flat-server.json");
			Files.writeString(legacy, "[{\"name\":\"legacy\",\"x\":303,\"y\":64,\"z\":0}]");
			String exported = ImportExportDataService.buildExportJson(new ExportTarget(TargetMode.ALL_WORLDS, "All worlds"));
			assertNotNull(exported);
			JsonObject envelope = JsonParser.parseString(exported).getAsJsonObject();
			assertEquals("ALL_WORLDS", envelope.get("scope").getAsString());
			assertEquals(3, envelope.getAsJsonArray("worlds").size());
			Map<String, Integer> positions = new HashMap<>();
			Map<String, String> names = new HashMap<>();
			for (var worldElement : envelope.getAsJsonArray("worlds")) {
				JsonObject world = worldElement.getAsJsonObject();
				JsonObject dimension = world.getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld");
				assertEquals(1, ImportExportDataService.dimensionItemCount(dimension));
				JsonObject point = dimension.getAsJsonArray("items").get(0).getAsJsonObject();
				String id = world.get("worldId").getAsString();
				assertNull(positions.put(id, point.getAsJsonArray("pos").get(0).getAsInt()));
				names.put(id, point.get("name").getAsString());
			}
			assertEquals(Map.of("deleted-minecraft-save", 101, "192.168.1.8_50123", 202, "old-flat-server", 303), positions);
			assertEquals(Map.of("deleted-minecraft-save", "modern", "192.168.1.8_50123", "lan", "old-flat-server", "legacy"), names);
			assertSame(active, WaypointStorage.getActiveLocation());
			assertFalse(Files.exists(directory.resolve("servers.dat")));
			assertFalse(Files.exists(directory.resolve("saves")));
		} finally {
			WaypointStorage.setActiveLocation(previous);
			ModPaths.setGameDirOverrideForTests(null);
		}
	}

	private static void write(Path path, String name, int x) throws Exception {
		Files.createDirectories(path.getParent());
		Files.writeString(path, "{\"format\":10,\"items\":[{\"id\":\"" + name + "\",\"name\":\"" + name
			+ "\",\"type\":\"waypoint\",\"pos\":[" + x + ",64,0]}]}");
	}
}
