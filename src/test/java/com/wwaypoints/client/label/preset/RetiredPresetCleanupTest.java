package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.SaveMigration;
import com.wwaypoints.client.StartupStateService;
import com.wwaypoints.client.WaypointTemplates;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RetiredPresetCleanupTest {
	private static final List<String> NAMES = List.of("Small", "Medium", "Big", " small ");
	@TempDir
	Path gameDir;

	@BeforeEach
	void setUp() {
		ModPaths.setGameDirOverrideForTests(gameDir);
		LabelPresetStore.resetForTests();
	}

	@AfterEach
	void tearDown() {
		WaypointTemplates.clearNoSave();
		LabelPresetStore.resetForTests();
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void playerPresetsWithRetiredNamesSurviveRestart() {
		List<String> ids = new ArrayList<>();
		for (String name : NAMES) {
			LabelPreset preset = LabelPresetStore.createFromBuiltIn("builtin.text", "Mine");
			assertTrue(LabelPresetStore.renamePreset(preset.id, name));
			ids.add(preset.id);
		}
		restart();
		for (int i = 0; i < ids.size(); i++) {
			LabelPreset preset = LabelPresetStore.findById(ids.get(i));
			assertNotNull(preset, NAMES.get(i));
			assertEquals(NAMES.get(i).trim(), preset.name);
		}
	}

	@Test
	void copiesWithARetiredIdAreStillRemoved() {
		LabelPreset preset = LabelPresetStore.createFromBuiltIn("builtin.text", "Old copy");
		preset.builtInId = "default.small";
		LabelPresetStore.save();
		restart();
		assertNull(LabelPresetStore.findById(preset.id));
	}

	@Test
	void startupMigrationKeepsThePlayersScaleCurve() {
		LabelPreset preset = LabelPresetStore.createFromBuiltIn("builtin.text", "Medium");
		preset.composition.groupOffsetX = 7;
		preset.globals.scaleAnchorDistances = new int[]{1, 100};
		preset.globals.scaleAnchorSizes = new int[]{40, 9};
		LabelPresetStore.save();
		restart();

		ModConfig config = new ModConfig();
		config.scaleCurvesTunedV3 = false;
		config.scaleAnchorsInstalledV1 = false;
		config.scaleAnchorsInstalledV2 = false;
		StartupStateService.load(config);

		LabelPreset loaded = LabelPresetStore.findById(preset.id);
		assertArrayEquals(new int[]{1, 100}, loaded.globals.scaleAnchorDistances);
		assertArrayEquals(new int[]{40, 9}, loaded.globals.scaleAnchorSizes);
	}

	private static void restart() {
		LabelPresetStore.resetForTests();
		LabelPresetStore.ensureLoaded();
	}
}
