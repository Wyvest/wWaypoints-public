package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FactoryResetServiceTest {
	@TempDir
	Path gameDir;

	@AfterEach
	void tearDown() {
		LabelPresetStore.resetForTests();
		SaveMigration.resetForTests();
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

	@Test
	void restoresExactShippingPresetsAndSynchronizesFreshConfig() {
		ModPaths.setGameDirOverrideForTests(gameDir);
		LabelPresetStore.resetForTests();
		SaveMigration.resetForTests();

		LabelPreset corrupted = LabelPresetStore.defaultPreset();
		assertNotNull(corrupted);
		corrupted.composition.distance.scale = 1.0F;
		corrupted.composition.distance.hideWhenNear = true;
		corrupted.composition.distance.showOnlyWhenFacing = false;
		corrupted.composition.icon.style.outlineThicknessPercent = 50;
		corrupted.composition.icon.style.coloredOutline = true;
		LabelPresetStore.save();

		ModConfig config = ConfigStorage.createDefaultConfig();
		FactoryResetService.restoreShippingLabelDefaults(config);

		LabelPreset restored = LabelPresetStore.defaultPreset();
		assertNotNull(restored);
		assertTrue(LabelCompositions.equals(BuiltInPresets.compositionFor("builtin.icon"), restored.composition));
		assertEquals(restored.id, config.activeLabelPresetId);
		assertTrue(LabelCompositions.equals(restored.composition, config.defaultLabelComposition));

		var presets = LabelPresetStore.myPresets();
		LabelPreset blockOnly = presets.get(presets.size() - 1);
		assertEquals(LabelPresetStore.BLOCK_ONLY_PRESET_ID, blockOnly.id);
		assertTrue(blockOnly.blockOnly);
		assertFalse(blockOnly.visibleInLists);
	}
}
