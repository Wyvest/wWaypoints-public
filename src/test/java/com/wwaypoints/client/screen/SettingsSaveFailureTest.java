package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.SaveMigration;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

class SettingsSaveFailureTest {
	private final WaypointStorage.WorldLocation previousLocation = WaypointStorage.getActiveLocation();
	@TempDir Path directory;
	private Field config;
	private Object previousConfig;

	@BeforeEach
	void setUp() throws Exception {
		WaypointStorage.flushPendingSaves();
		ModPaths.setGameDirOverrideForTests(directory);
		SaveMigration.resetForTests();
		LabelPresetStore.resetForTests();
		LabelPresetStore.ensureLoaded();
		WaypointTemplates.clearNoSave();
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "Home"));
		config = WaypointsClient.class.getDeclaredField("config");
		config.setAccessible(true);
		previousConfig = config.get(null);
		ModConfig current = ConfigStorage.createDefaultConfig();
		current.importExportLastFolder = "in-use-now";
		// A complete backup requires settings that finished these migrations.
		current.scaleCurvesTunedV3 = true;
		current.scaleAnchorsInstalledV1 = true;
		current.scaleAnchorsInstalledV2 = true;
		config.set(null, current);
	}

	@AfterEach
	void tearDown() throws Exception {
		WaypointStorage.flushPendingSaves();
		config.set(null, previousConfig);
		WaypointStorage.setActiveLocation(previousLocation);
		LabelPresetStore.resetForTests();
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void aBackupIsNotMadeWhenTheCurrentSettingsCannotBeSaved() throws Exception {
		blockSettingsFile();
		Path backup = directory.resolve("backup.zip");

		assertFalse(ConfigStorage.trySave(WaypointsClient.getConfig()));
		assertFalse(SettingsBackupActions.createBackup(backup, false, () -> fail("nothing else is saved")));

		assertFalse(Files.exists(backup));
	}

	@Test
	void aBackupHoldsTheSettingsInUse() throws Exception {
		Path backup = directory.resolve("backup.zip");

		assertTrue(SettingsBackupActions.createBackup(backup, false, () -> {
			LabelPresetStore.save();
			WaypointTemplates.save();
		}));

		try (ZipFile zip = new ZipFile(backup.toFile())) {
			var settings = zip.stream().filter(entry -> entry.getName().endsWith("config/wwaypoints.json")).findFirst().orElseThrow();
			String json = new String(zip.getInputStream(settings).readAllBytes(), StandardCharsets.UTF_8);
			assertTrue(json.contains("in-use-now"));
		}
	}

	/** A folder with a file in it cannot be replaced by the settings file on any system. */
	private static void blockSettingsFile() throws Exception {
		Files.createDirectories(ConfigStorage.getPath().resolve("in-the-way"));
	}
}
