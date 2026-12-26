package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.SaveMigration;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class PresetDeletionServiceTest {
	@TempDir
	Path gameDir;
	private ModConfig previousConfig;
	private final ModConfig config = new ModConfig();

	@BeforeEach
	void setUp() throws ReflectiveOperationException {
		previousConfig = swapConfig(config);
		ModPaths.setGameDirOverrideForTests(gameDir);
		SaveMigration.resetForTests();
		LabelPresetStore.resetForTests();
	}

	@AfterEach
	void tearDown() throws ReflectiveOperationException {
		WaypointsClient.waypointManager.replaceAll(List.of(), Map.of());
		LabelPresetStore.resetForTests();
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
		swapConfig(previousConfig);
	}

	private static ModConfig swapConfig(ModConfig next) throws ReflectiveOperationException {
		var field = WaypointsClient.class.getDeclaredField("config");
		field.setAccessible(true);
		var previous = (ModConfig)field.get(null);
		field.set(null, next);
		return previous;
	}

	@Test
	void refusedDeletionLeavesEveryReferenceAlone() throws Exception {
		LabelPreset only = keepOneRegularPreset();
		LabelPreset blockOnly = LabelPresetStore.findById(LabelPresetStore.BLOCK_ONLY_PRESET_ID);
		config.activeLabelPresetId = only.id;
		Waypoint waypoint = new Waypoint("wp", BlockPos.ZERO, "Home", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		waypoint.setSourcePresetId(only.id);
		WaypointsClient.waypointManager.replaceAll(List.of(waypoint), Map.of());
		Path save = writeSave("Worlds/Singleplayer/Other/minecraft_overworld.json", only.id);
		String before = Files.readString(save);

		assertFalse(LabelPresetStore.canDeletePreset(only.id));
		assertFalse(LabelPresetStore.canDeletePreset(blockOnly.id));
		PresetDeletionService.applyDeletion(only, blockOnly);

		assertNotNull(LabelPresetStore.findById(only.id));
		assertEquals(only.id, waypoint.getSourcePresetId());
		assertEquals(only.id, config.activeLabelPresetId);
		assertEquals(before, Files.readString(save));
	}

	@Test
	void archivedSavesAreNeitherCountedNorRewritten() throws Exception {
		LabelPreset deleted = LabelPresetStore.createFromBuiltIn("builtin.text", "Old");
		LabelPreset replacement = LabelPresetStore.createFromBuiltIn("builtin.text", "New");
		Path live = writeSave("Worlds/Singleplayer/Other/minecraft_overworld.json", deleted.id);
		Path archived = writeSave("Deleted Saves/Singleplayer/id/Other/minecraft_overworld.json", deleted.id);
		Path backup = Files.writeString(archived.resolveSibling(archived.getFileName() + ".bak"), "recovery copy");
		String before = Files.readString(archived);

		assertEquals(List.of(live.toAbsolutePath().normalize()), PresetDeletionService.waypointSaveFiles());
		PresetDeletionService.replacePresetReferencesInAllSaves(deleted, replacement);

		assertTrue(Files.readString(live).contains(replacement.id));
		assertEquals(before, Files.readString(archived));
		assertEquals("recovery copy", Files.readString(backup));
	}

	private static LabelPreset keepOneRegularPreset() {
		List<LabelPreset> regular = LabelPresetStore.myPresets().stream().filter(p -> !LabelPresetStore.isBlockOnlyPreset(p)).toList();
		for (LabelPreset preset : regular.subList(1, regular.size())) {
			assertTrue(LabelPresetStore.canDeletePreset(preset.id));
			assertTrue(LabelPresetStore.deletePreset(preset.id));
		}
		return regular.get(0);
	}

	private Path writeSave(String relative, String presetId) throws Exception {
		Path file = ModPaths.baseDir().resolve(relative);
		Files.createDirectories(file.getParent());
		return Files.writeString(file, "{\"items\":[{\"label\":{\"preset\":\"" + presetId + "\"}}]}");
	}
}
