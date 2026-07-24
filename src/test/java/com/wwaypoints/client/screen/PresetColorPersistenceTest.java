package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PresetColorPersistenceTest {
	@TempDir
	Path gameDir;

	@BeforeEach
	void setUp() {
		ModPaths.setGameDirOverrideForTests(gameDir);
		LabelPresetStore.resetForTests();
	}

	@AfterEach
	void tearDown() {
		LabelPresetStore.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void exportImportRoundTripRetainsFixedColorPolicy() throws Exception {
		LabelPreset source = LabelPresetStore.createDefaultTextPreset("Colored");
		assertNotNull(source);
		LabelPresetStore.updatePresetColorPolicy(source.id, ModConfig.DefaultColorRule.FIXED, 0x13579B);
		Path file = gameDir.resolve("colored.wwpreset.json");
		Files.writeString(file, PresetImportExportService.buildPresetExportJson(LabelPresetStore.findById(source.id)));

		LabelPreset imported = PresetImportExportService.importPresetFile(file);

		assertNotNull(imported);
		assertEquals(ModConfig.DefaultColorRule.FIXED, imported.colorRule);
		assertEquals(0x13579B, imported.fixedColorRgb);
	}

	@Test
	void duplicateAndResetPreservePresetColorPolicy() {
		LabelPreset source = LabelPresetStore.createDefaultTextPreset("Colored");
		assertNotNull(source);
		LabelPresetStore.updatePresetColorPolicy(source.id, ModConfig.DefaultColorRule.FIXED, 0x2468AC);

		LabelPreset duplicate = LabelPresetStore.duplicatePreset(source.id, "Colored Copy");
		assertNotNull(duplicate);
		assertEquals(ModConfig.DefaultColorRule.FIXED, duplicate.colorRule);
		assertEquals(0x2468AC, duplicate.fixedColorRgb);

		LabelPresetStore.resetPresetToOrigin(source.id);
		LabelPreset reset = LabelPresetStore.findById(source.id);
		assertNotNull(reset);
		assertEquals(ModConfig.DefaultColorRule.FIXED, reset.colorRule);
		assertEquals(0x2468AC, reset.fixedColorRgb);
	}
}
