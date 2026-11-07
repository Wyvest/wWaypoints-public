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
	void creationDraftCopyPreservesBlockOnlyAndLabelOverrides() {
		WaypointCreationStyle source = new WaypointCreationStyle();
		source.hiddenLabel = true;
		source.presetId = "preset";
		source.iconScale = 1.75f;
		source.labelFadeStartBlocks = 12.0f;
		source.labelFadeEndBlocks = 48.0f;

		WaypointCreationStyle copy = source.copy();

		assertNotSame(source, copy);
		assertTrue(copy.hiddenLabel);
		assertEquals("preset", copy.presetId);
		assertEquals(1.75f, copy.iconScale);
		assertEquals(12.0f, copy.labelFadeStartBlocks);
		assertEquals(48.0f, copy.labelFadeEndBlocks);
	}

	@Test
	void creationDraftUsesDefaultBlockSentinel() {
		assertEquals(WaypointIcons.DEFAULT_BLOCK_ICON_ID, new WaypointCreationStyle().iconId);
	}

	@Test
	void settingsImportPreservesRetiredCreationPreferencesWithoutInterpretingThem() {
		ModConfig config = ConfigStorage.fromJson("""
			{
			  "singleWaypointDefaults": {"iconId": "minecraft:grass_block"},
			  "clumpDefaults": {"iconId": "minecraft:grass_block"},
			  "groupDefaults": {"iconId": "minecraft:grass_block"}
			}
			""");

		assertNotNull(config);
		assertEquals("minecraft:grass_block", config.legacySingleWaypointDefaults.getAsJsonObject().get("iconId").getAsString());
		assertEquals("minecraft:grass_block", config.legacyClumpDefaults.getAsJsonObject().get("iconId").getAsString());
		assertEquals("minecraft:grass_block", config.legacyGroupDefaults.getAsJsonObject().get("iconId").getAsString());
		JsonObject exported = new Gson().fromJson(ConfigStorage.toJson(config), JsonObject.class);
		assertEquals(config.legacySingleWaypointDefaults, exported.get("singleWaypointDefaults"));
		assertEquals(config.legacyClumpDefaults, exported.get("clumpDefaults"));
		assertEquals(config.legacyGroupDefaults, exported.get("groupDefaults"));
	}

	@Test
	void newSettingsDoNotSynthesizeRetiredCreationPreferences() {
		JsonObject exported = new Gson().fromJson(ConfigStorage.toJson(new ModConfig()), JsonObject.class);
		assertFalse(exported.has("singleWaypointDefaults"));
		assertFalse(exported.has("clumpDefaults"));
		assertFalse(exported.has("groupDefaults"));
		assertFalse(exported.has("defaultsMode"));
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
