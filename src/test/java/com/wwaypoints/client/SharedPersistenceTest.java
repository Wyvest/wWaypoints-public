package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SharedPersistenceTest {
	@TempDir
	Path tempDir;

	@Test
	void typeDefaultsCopyIncludesUiAndLabelState() {
		ModConfig.TypeDefaults source = new ModConfig.TypeDefaults();
		source.hiddenLabel = true;
		source.extraOptions = true;
		source.defaultLabelPresetId = "preset";
		source.iconScale = 1.75f;
		source.labelFadeStartBlocks = 12.0f;
		source.labelFadeEndBlocks = 48.0f;

		ModConfig.TypeDefaults copy = source.copy();

		assertNotSame(source, copy);
		assertTrue(copy.hiddenLabel);
		assertTrue(copy.extraOptions);
		assertEquals("preset", copy.defaultLabelPresetId);
		assertEquals(1.75f, copy.iconScale);
		assertEquals(12.0f, copy.labelFadeStartBlocks);
		assertEquals(48.0f, copy.labelFadeEndBlocks);
	}

	@Test
	void typeDefaultsUseDefaultBlockSentinel() {
		assertEquals(WaypointIcons.DEFAULT_BLOCK_ICON_ID, new ModConfig.TypeDefaults().iconId);
	}

	@Test
	void settingsImportNormalizesLegacyGrassTypeDefaultsToDefaultBlock() {
		ModConfig config = ConfigStorage.fromJson("""
			{
			  "singleWaypointDefaults": {"iconId": "minecraft:grass_block"},
			  "clumpDefaults": {"iconId": "minecraft:grass_block"},
			  "groupDefaults": {"iconId": "minecraft:grass_block"}
			}
			""");

		assertNotNull(config);
		assertEquals(WaypointIcons.DEFAULT_BLOCK_ICON_ID, config.singleWaypointDefaults.iconId);
		assertEquals(WaypointIcons.DEFAULT_BLOCK_ICON_ID, config.clumpDefaults.iconId);
		assertEquals(WaypointIcons.DEFAULT_BLOCK_ICON_ID, config.groupDefaults.iconId);
	}

	@Test
	void atomicJsonWriteReplacesFileAndKeepsBackup() throws Exception {
		Gson gson = new Gson();
		Path path = tempDir.resolve("settings.json");
		JsonObject first = new JsonObject();
		first.addProperty("version", 1);
		JsonObject second = new JsonObject();
		second.addProperty("version", 2);

		assertTrue(AtomicJsonFile.write(path, gson, first));
		assertTrue(AtomicJsonFile.write(path, gson, second));

		assertEquals(2, gson.fromJson(Files.readString(path), JsonObject.class).get("version").getAsInt());
		Path backup = path.resolveSibling("settings.json.bak");
		assertEquals(1, gson.fromJson(Files.readString(backup), JsonObject.class).get("version").getAsInt());
		assertFalse(Files.exists(path.resolveSibling("settings.json.tmp")));
	}
}
