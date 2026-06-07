package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class SaveMigrationTest {
	@TempDir
	Path gameDir;

	@BeforeEach
	void setUp() {
		WwPaths.setGameDirOverrideForTests(gameDir);
		WwSaveMigration.resetForTests();
		LabelPresetStore.resetForTests();
		WaypointStorage.clearActiveLocation();
		WaypointStorage.setLegacyColorLabelsOverrideForTests(null);
	}

	@AfterEach
	void tearDown() {
		WaypointStorage.setLegacyColorLabelsOverrideForTests(null);
		WaypointStorage.clearActiveLocation();
		LabelPresetStore.resetForTests();
		WwSaveMigration.resetForTests();
		WwPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void backsUpOldFolderAndBootstrapsBuiltInsIdempotently() throws Exception {
		Path oldWorld = gameDir.resolve("wwaypoints").resolve("worlds").resolve("demo");
		Files.createDirectories(oldWorld);
		Files.writeString(oldWorld.resolve("overworld.json"), """
			{
			  "version": 9,
			  "waypoints": []
			}
			""");
		Path configDir = gameDir.resolve("wwaypoints").resolve("config");
		Files.createDirectories(configDir);
		Files.writeString(configDir.resolve("wwaypoints.json"), """
			{
			  "colorLabels": true
			}
			""");
		Path currentWorld = gameDir.resolve("wwaypoints").resolve("Worlds").resolve("Singleplayer").resolve("current");
		Files.createDirectories(currentWorld);
		Files.writeString(currentWorld.resolve("minecraft_overworld.json"), """
			{
			  "schema": "wwaypoints.dimension",
			  "format": 10,
			  "items": []
			}
			""");

		WwConfig config = WwConfigStorage.load();
		LabelPresetStore.ensureLoaded();
		WwSaveMigration.ensureOldDataBackupIfNeeded();
		WwSaveMigration.ensureOldDataBackupIfNeeded();

		Path backup = gameDir.resolve("wwaypoints_old");
		assertTrue(Files.exists(backup.resolve("worlds").resolve("demo").resolve("overworld.json")));
		assertTrue(Files.exists(backup.resolve("config").resolve("wwaypoints.json")));
		String backupTree = describeTree(backup);
		assertFalse(backupTree.contains("Singleplayer"), backupTree);
		assertTrue(Files.readString(backup.resolve("readme.txt")).contains("Rename .minecraft/wwaypoints_old"));
		assertEquals(WwSaveMigration.CURRENT_SAVE_MIGRATION_VERSION, config.saveMigrationVersion);
		assertEquals(Boolean.TRUE, config.legacyColorLabelsForPresetMigration);

		Map<String, LabelPreset> byBuiltIn = LabelPresetStore.myPresets().stream()
			.filter(p -> p.builtInId != null && !p.builtInId.isBlank())
			.collect(Collectors.toMap(p -> p.builtInId, Function.identity(), (a, b) -> a));
		for (String builtInId : BuiltInPresets.DEFAULT_INSTALLED) {
			assertTrue(byBuiltIn.containsKey(builtInId), builtInId);
		}
		assertEquals("builtin.icon", LabelPresetStore.defaultPreset().builtInId);

		int presetCount = LabelPresetStore.myPresets().size();
		LabelPresetStore.resetForTests();
		LabelPresetStore.ensureLoaded();
		assertEquals(presetCount, LabelPresetStore.myPresets().size());
	}

	@Test
	void doesNotCreateOldBackupForOnlyCurrentFormatFiles() throws Exception {
		Path configDir = gameDir.resolve("wwaypoints").resolve("config");
		Files.createDirectories(configDir);
		Files.writeString(configDir.resolve("wwaypoints.json"), """
			{
			  "saveMigrationVersion": 1,
			  "colorLabels": false
			}
			""");
		Files.writeString(configDir.resolve("wwaypoints_label_presets.json"), """
			{
			  "formatVersion": 3,
			  "myPresets": []
			}
			""");
		Path currentWorld = gameDir.resolve("wwaypoints").resolve("Worlds").resolve("Singleplayer").resolve("current");
		Files.createDirectories(currentWorld);
		Files.writeString(currentWorld.resolve("minecraft_overworld.json"), """
			{
			  "schema": "wwaypoints.dimension",
			  "format": 10,
			  "items": []
			}
			""");

		WwSaveMigration.ensureOldDataBackupIfNeeded();

		assertFalse(Files.exists(gameDir.resolve("wwaypoints_old")), () -> describeTree(gameDir));
	}

	@Test
	void oldBackupSkipsCurrentPresetStoreFiles() throws Exception {
		Path configDir = gameDir.resolve("wwaypoints").resolve("config");
		Files.createDirectories(configDir);
		Files.writeString(configDir.resolve("wwaypoints.json"), """
			{
			  "colorLabels": false
			}
			""");
		Files.writeString(configDir.resolve("wwaypoints_label_presets.json"), """
			{
			  "formatVersion": 3,
			  "myPresets": []
			}
			""");

		WwSaveMigration.ensureOldDataBackupIfNeeded();

		Path backup = gameDir.resolve("wwaypoints_old");
		assertTrue(Files.exists(backup.resolve("config").resolve("wwaypoints.json")));
		assertFalse(Files.exists(backup.resolve("config").resolve("wwaypoints_label_presets.json")));
	}

	@Test
	void mapsLegacyLabelsToColoredBuiltInPresets() throws Exception {
		WaypointStorage.setLegacyColorLabelsOverrideForTests(true);
		LabelPresetStore.ensureLoaded();
		Path world = gameDir.resolve("wwaypoints").resolve("worlds").resolve("demo");
		Files.createDirectories(world);
		Files.writeString(world.resolve("overworld.json"), """
			{
			  "version": 9,
			  "waypoints": [
			    {"id":"initial","type":"NORMAL","name":"Initial","x":1,"y":64,"z":1,"iconId":"minecraft:grass_block","displayMode":"BOTH","labelType":"INITIAL"},
			    {"id":"icon","type":"NORMAL","name":"Icon","x":2,"y":64,"z":2,"iconId":"minecraft:stone","displayMode":"BOTH","labelType":"ICON"},
			    {"id":"text","type":"NORMAL","name":"Text","x":3,"y":64,"z":3,"iconId":"minecraft:dirt","displayMode":"LABEL_ONLY","labelType":"TEXT"},
			    {"id":"none","type":"NORMAL","name":"None","x":4,"y":64,"z":4,"iconId":"minecraft:dirt","displayMode":"BLOCK_ONLY","labelType":"NONE"},
			    {"id":"group","type":"GROUP","name":"Group","x":5,"y":64,"z":5,"iconId":"minecraft:dirt","displayMode":"LABEL_ONLY","labelType":"TEXT","groupMembers":["initial"]},
			    {"id":"folder","type":"FOLDER","name":"Folder","x":6,"y":64,"z":6,"iconId":"minecraft:dirt","displayMode":"LABEL_ONLY","labelType":"INITIAL","folderMembers":["group"]},
			    {"id":"clump","type":"CLUMP","name":"Clump","x":7,"y":64,"z":7,"iconId":"minecraft:oak_log","displayMode":"BOTH","labelType":"ICON","members":[{"x":7,"y":64,"z":7}]}
			  ]
			}
			""");

		WaypointStorage.LoadResult loaded = WaypointStorage.load("demo", WaypointStorage.DimensionKey.OVERWORLD);
		Map<String, Waypoint> byId = loaded.waypoints().stream().collect(Collectors.toMap(Waypoint::getId, Function.identity()));

		assertBuiltIn(byId.get("initial"), "builtin.icon_colored");
		assertFalse(byId.get("initial").hasLabelComposition());
		assertBuiltIn(byId.get("icon"), "builtin.icon_colored");
		assertEquals(IconElement.Source.BLOCK, byId.get("icon").getLabelComposition().icon.source);
		assertEquals("minecraft:stone", byId.get("icon").getLabelComposition().icon.iconId);
		assertBuiltIn(byId.get("text"), "builtin.text_colored");
		assertEquals(Waypoint.DisplayMode.BLOCK_ONLY, byId.get("none").getDisplayMode());
		assertFalse(byId.get("none").hasSourcePresetId());
		assertBuiltIn(byId.get("group"), "builtin.text_colored");
		assertBuiltIn(byId.get("folder"), "builtin.icon_colored");
		assertBuiltIn(byId.get("clump"), "builtin.icon_colored");
		assertEquals(IconElement.Source.BLOCK, byId.get("clump").getLabelComposition().icon.source);
		assertEquals("initial", loaded.groupsById().get("group").getMemberIds().getFirst());
		assertEquals("group", loaded.foldersById().get("folder").getMemberIds().getFirst());
	}

	@Test
	void waypointClipboardPreservesStylistPresetAndIconSource() {
		Waypoint source = new Waypoint("source", new BlockPos(10, 70, -4), "Source", 0xAA8844, "minecraft:stone", false, Waypoint.Type.NORMAL);
		source.setLabelType(Waypoint.LabelType.STYLIST);
		source.setSourcePresetId("preset-custom");
		source.setPendingBlockIconResolution(true);
		LabelComposition composition = new LabelComposition();
		IconElement icon = new IconElement();
		icon.source = IconElement.Source.CUSTOM;
		icon.iconId = "minecraft:diamond_block";
		icon.customIconFile = "marker.png";
		composition.icon = icon;
		source.setLabelComposition(composition);
		LabelGlobals globals = new LabelGlobals();
		globals.totalScale = 1.75f;
		globals.showDistance = false;
		source.setLabelGlobals(globals);

		String json = WaypointClipboard.toClipboardJson(List.of(source), Map.of(), Map.of(), Map.of());
		WaypointClipboard.Parsed parsed = WaypointClipboard.parse(json);

		assertNotNull(parsed);
		assertEquals(1, parsed.waypoints().size());
		Waypoint pasted = parsed.waypoints().getFirst();
		assertEquals(Waypoint.LabelType.STYLIST, pasted.getLabelType());
		assertEquals("preset-custom", pasted.getSourcePresetId());
		assertTrue(pasted.hasPendingBlockIconResolution());
		assertNotNull(pasted.getLabelComposition());
		assertNotNull(pasted.getLabelComposition().icon);
		assertEquals(IconElement.Source.CUSTOM, pasted.getLabelComposition().icon.source);
		assertEquals("minecraft:diamond_block", pasted.getLabelComposition().icon.iconId);
		assertEquals("marker.png", pasted.getLabelComposition().icon.customIconFile);
		assertNotNull(pasted.getLabelGlobals());
		assertEquals(1.75f, pasted.getLabelGlobals().totalScale);
		assertFalse(pasted.getLabelGlobals().showDistance);
	}

	@Test
	void invalidBackupsDoNotDisplaceLoadableBackup() throws Exception {
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(WwPaths.WorldKind.SINGLEPLAYER, "demo"));
		WaypointStorage.save(
			"ignored",
			WaypointStorage.DimensionKey.OVERWORLD,
			List.of(new Waypoint("one", new BlockPos(1, 64, 1), "One", 0x3366AA, "minecraft:stone", false, Waypoint.Type.NORMAL)),
			Map.of(),
			Map.of(),
			Map.of(),
			Set.of(),
			Set.of()
		);
		WaypointStorage.save(
			"ignored",
			WaypointStorage.DimensionKey.OVERWORLD,
			List.of(new Waypoint("two", new BlockPos(2, 64, 2), "Two", 0xAA6633, "minecraft:dirt", false, Waypoint.Type.NORMAL)),
			Map.of(),
			Map.of(),
			Map.of(),
			Set.of(),
			Set.of()
		);

		Path worldDir = gameDir.resolve("wwaypoints").resolve("Worlds").resolve("Singleplayer").resolve("demo");
		Path backupDir = worldDir.resolve("backups");
		for (int i = 0; i < 4; i++) {
			Path invalid = backupDir.resolve("minecraft_overworld.2099-01-01_00-00-0" + i + ".json");
			Files.writeString(invalid, "{ broken " + i);
			Files.setLastModifiedTime(invalid, FileTime.from(Instant.parse("2099-01-01T00:00:0" + i + "Z")));
		}

		WaypointStorage.save(
			"ignored",
			WaypointStorage.DimensionKey.OVERWORLD,
			List.of(new Waypoint("three", new BlockPos(3, 64, 3), "Three", 0x66AA33, "minecraft:grass_block", false, Waypoint.Type.NORMAL)),
			Map.of(),
			Map.of(),
			Map.of(),
			Set.of(),
			Set.of()
		);

		try (java.util.stream.Stream<Path> stream = Files.list(backupDir)) {
			List<Path> backups = stream
				.filter(p -> p.getFileName().toString().startsWith("minecraft_overworld.") && p.getFileName().toString().endsWith(".json"))
				.toList();
			assertFalse(backups.isEmpty());
			assertTrue(backups.size() <= 3);
			for (Path backup : backups) {
				assertTrue(Files.readString(backup).contains("\"schema\""));
			}
		}
	}

	private static void assertBuiltIn(Waypoint waypoint, String builtInId) {
		assertNotNull(waypoint);
		assertEquals(Waypoint.LabelType.STYLIST, waypoint.getLabelType());
		assertTrue(waypoint.hasSourcePresetId());
		LabelPreset preset = LabelPresetStore.findById(waypoint.getSourcePresetId());
		assertNotNull(preset);
		assertEquals(builtInId, preset.builtInId);
	}

	private static String describeTree(Path root) {
		try (java.util.stream.Stream<Path> stream = Files.walk(root)) {
			return stream
				.map(root::relativize)
				.map(Path::toString)
				.sorted()
				.collect(Collectors.joining(System.lineSeparator()));
		} catch (Exception e) {
			return e.toString();
		}
	}
}
