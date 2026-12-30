package com.wwaypoints.client.screen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.google.gson.Gson;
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

	private static final String CLUMP = "{\"id\":\"%s\",\"type\":\"clump\",\"name\":\"Wall\",\"blocks\":[],"
		+ "\"cuboids\":[{\"from\":[0,0,0],\"to\":[1,0,0]}],\"label\":{\"preset\":\"%s\"}}";

	@Test
	void compactClumpsInOtherSavesAreCountedAndRemapped() {
		LabelPreset deleted = LabelPresetStore.createFromBuiltIn("builtin.text", "Old");
		LabelPreset replacement = LabelPresetStore.createFromBuiltIn("builtin.text", "New");
		JsonObject root = JsonParser.parseString("{\"format\":11,\"items\":[{\"id\":\"a\",\"label\":{\"preset\":\"" + deleted.id
			+ "\"}}],\"v11Clumps\":[" + CLUMP.formatted("b", deleted.id) + "," + CLUMP.formatted("c", "another")
			+ "],\"itemOrder\":[\"b\",\"a\",\"c\"]}").getAsJsonObject();
		JsonObject expected = root.deepCopy();
		expected.getAsJsonArray("items").get(0).getAsJsonObject().getAsJsonObject("label").addProperty("preset", replacement.id);
		expected.getAsJsonArray("v11Clumps").get(0).getAsJsonObject().getAsJsonObject("label").addProperty("preset", replacement.id);

		assertEquals(2, PresetDeletionService.countPresetReferences(root, deleted).total());
		assertTrue(PresetDeletionService.replacePresetReferences(root, deleted, replacement));
		assertEquals(expected, root);
	}

	@Test
	void aSaveWithoutTheDeletedPresetIsNotRewritten() throws Exception {
		LabelPreset deleted = LabelPresetStore.createFromBuiltIn("builtin.text", "Old");
		LabelPreset replacement = LabelPresetStore.createFromBuiltIn("builtin.text", "New");
		Path save = writeSave("Worlds/Singleplayer/Other/minecraft_overworld.json", "another");
		String before = "{ \"format\":11, \"items\":[], \"v11Clumps\":[" + CLUMP.formatted("c", "another") + "] }";
		Files.writeString(save, before);

		PresetDeletionService.replacePresetReferencesInAllSaves(deleted, replacement);

		assertEquals(before, Files.readString(save));
		assertFalse(Files.exists(save.resolveSibling(save.getFileName() + ".bak")));
	}

	@Test
	void aLayoutThePlayerChangedSurvivesRemappingInOtherSaves() {
		LabelPreset deleted = LabelPresetStore.createFromBuiltIn("builtin.text", "Old");
		LabelPreset replacement = LabelPresetStore.createFromBuiltIn("builtin.text", "New");
		deleted.composition = layout(1.0F, IconElement.Source.FIRST_LETTER);
		replacement.composition = layout(2.0F, IconElement.Source.FIRST_LETTER);
		String own = new Gson().toJson(layout(30.0F, IconElement.Source.BLOCK));
		JsonObject item = JsonParser.parseString("{\"label\":{\"preset\":\"" + deleted.id
			+ "\",\"customized\":true,\"customizations\":{\"composition\":" + own + "}}}").getAsJsonObject();
		JsonObject legacy = JsonParser.parseString("{\"sourcePresetId\":\"" + deleted.id
			+ "\",\"labelType\":\"STYLIST\",\"labelComposition\":" + own + "}").getAsJsonObject();
		JsonObject expectedItem = item.deepCopy();
		expectedItem.getAsJsonObject("label").addProperty("preset", replacement.id);
		JsonObject expectedLegacy = legacy.deepCopy();
		expectedLegacy.addProperty("sourcePresetId", replacement.id);

		assertTrue(PresetDeletionService.replaceV10ItemReference(item, deleted, replacement));
		assertTrue(PresetDeletionService.replaceLegacyWaypointReference(legacy, deleted, replacement));

		assertEquals(expectedItem, item);
		assertEquals(expectedLegacy, legacy);
	}

	@Test
	void anIconOnlyChangeStillFollowsTheReplacementLayout() {
		LabelPreset deleted = LabelPresetStore.createFromBuiltIn("builtin.text", "Old");
		LabelPreset replacement = LabelPresetStore.createFromBuiltIn("builtin.text", "New");
		deleted.composition = layout(1.0F, IconElement.Source.FIRST_LETTER);
		replacement.composition = layout(2.0F, IconElement.Source.FIRST_LETTER);
		JsonObject item = JsonParser.parseString("{\"label\":{\"preset\":\"" + deleted.id
			+ "\",\"customized\":true,\"customizations\":{\"composition\":"
			+ new Gson().toJson(layout(1.0F, IconElement.Source.BLOCK)) + "}}}").getAsJsonObject();

		assertTrue(PresetDeletionService.replaceV10ItemReference(item, deleted, replacement));

		LabelComposition result = new Gson().fromJson(item.getAsJsonObject("label").getAsJsonObject("customizations")
			.get("composition"), LabelComposition.class);
		assertEquals(2.0F, result.groupOffsetX);
		assertEquals(IconElement.Source.BLOCK, result.icon.source);
	}

	private static LabelComposition layout(float offset, IconElement.Source source) {
		LabelComposition composition = LabelCompositions.defaultComposition();
		composition.groupOffsetX = offset;
		composition.icon = new IconElement();
		composition.icon.source = source;
		return composition;
	}

	@Test
	void deletionWaitsForASaveThatIsStillBeingWritten() throws Exception {
		LabelPreset deleted = LabelPresetStore.createFromBuiltIn("builtin.text", "Old");
		LabelPreset replacement = LabelPresetStore.createFromBuiltIn("builtin.text", "New");
		Path save = writeSave("Worlds/Singleplayer/Other/minecraft_overworld.json", deleted.id);
		String newer = "{\"items\":[{\"name\":\"Just renamed\",\"label\":{\"preset\":\"" + deleted.id + "\"}}]}";
		var enqueue = Class.forName("com.wwaypoints.client.WaypointSaveQueue").getDeclaredMethod("enqueueTask", Runnable.class);
		enqueue.setAccessible(true);
		enqueue.invoke(null, (Runnable)() -> {
			try {
				Thread.sleep(200);
				Files.writeString(save, newer);
			} catch (Exception failure) {
				throw new IllegalStateException(failure);
			}
		});

		PresetDeletionService.replacePresetReferencesInAllSaves(deleted, replacement);
		com.wwaypoints.client.WaypointStorage.flushPendingSaves();

		String saved = Files.readString(save);
		assertTrue(saved.contains("Just renamed"));
		assertTrue(saved.contains(replacement.id));
		assertFalse(saved.contains(deleted.id));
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
