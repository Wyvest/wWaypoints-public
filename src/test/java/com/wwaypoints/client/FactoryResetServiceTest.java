package com.wwaypoints.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FactoryResetServiceTest {
	@TempDir
	Path gameDir;

	@AfterEach
	void tearDown() {
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void deletesOwnedDataAndKnownLegacyClientFilesOnly() throws Exception {
		ModPaths.setGameDirOverrideForTests(gameDir);

		Path currentConfig = ModPaths.configDir().resolve("wwaypoints.json");
		Path worldSave = ModPaths.worldsRootDir().resolve("Singleplayer").resolve("World").resolve("minecraft_overworld.json");
		Path customIcon = ModPaths.customIconsDir().resolve("icon.png");
		Path legacyConfig = ModPaths.legacyConfigDir().resolve("wwaypoints.json");
		Path legacyPresetBackup = ModPaths.legacyConfigDir().resolve("wwaypoints_label_presets.json.bak");
		Path unrelatedConfig = ModPaths.legacyConfigDir().resolve("sodium-options.json");

		Files.createDirectories(currentConfig.getParent());
		Files.writeString(currentConfig, "{}");
		Files.createDirectories(worldSave.getParent());
		Files.writeString(worldSave, "{}");
		Files.createDirectories(customIcon.getParent());
		Files.writeString(customIcon, "png");
		Files.createDirectories(legacyConfig.getParent());
		Files.writeString(legacyConfig, "{}");
		Files.writeString(legacyPresetBackup, "{}");
		Files.writeString(unrelatedConfig, "{}");

		FactoryResetService.Result result = FactoryResetService.deleteAllPersistentData();

		assertTrue(result.success());
		assertFalse(Files.exists(ModPaths.baseDir()));
		assertFalse(Files.exists(legacyConfig));
		assertFalse(Files.exists(legacyPresetBackup));
		assertTrue(Files.exists(unrelatedConfig));
	}
}
