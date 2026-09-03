package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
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
		ModPaths.setGameDirOverrideForTests(gameDir);
		SaveMigration.resetForTests();
		LabelPresetStore.resetForTests();
		WaypointStorage.clearActiveLocation();
		WaypointStorage.setLegacyColorLabelsOverrideForTests(null);
	}

	@AfterEach
	void tearDown() {
		WaypointStorage.setLegacyColorLabelsOverrideForTests(null);
		WaypointStorage.clearActiveLocation();
		LabelPresetStore.resetForTests();
		SaveMigration.resetForTests();
		ModPaths.setGameDirOverrideForTests(null);
	}

	@Test
	void defaultPresetRepairUsesInstalledDefaultAndOptionallyReplacesSimpleBuiltIn() {
		LabelPresetStore.ensureLoaded();
		String fallback = LabelPresetStore.defaultPresetId();
		assertNotNull(fallback);
		assertFalse(fallback.isBlank());

		ModConfig.TypeDefaults missing = new ModConfig.TypeDefaults();
		missing.defaultLabelPresetId = "missing-preset";
		assertTrue(LabelPresetStore.repairDefaultPresetId(missing, fallback, false));
		assertEquals(fallback, missing.defaultLabelPresetId);
		assertFalse(LabelPresetStore.repairDefaultPresetId(missing, fallback, false));

		String simple = LabelPresetStore.builtInPresetId("builtin.simple");
		if (simple != null && !simple.isBlank() && !simple.equals(fallback)) {
			ModConfig.TypeDefaults oldSimple = new ModConfig.TypeDefaults();
			oldSimple.defaultLabelPresetId = simple;
			assertFalse(LabelPresetStore.repairDefaultPresetId(oldSimple, fallback, false));
			assertEquals(simple, oldSimple.defaultLabelPresetId);
			assertTrue(LabelPresetStore.repairDefaultPresetId(oldSimple, fallback, true));
			assertEquals(fallback, oldSimple.defaultLabelPresetId);
		}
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

		ModConfig config = ConfigStorage.load();
		LabelPresetStore.ensureLoaded();
		SaveMigration.ensureOldDataBackupIfNeeded();
		SaveMigration.ensureOldDataBackupIfNeeded();

		Path backup = gameDir.resolve("wwaypoints_old");
		assertTrue(Files.exists(backup.resolve("worlds").resolve("demo").resolve("overworld.json")));
		assertTrue(Files.exists(backup.resolve("config").resolve("wwaypoints.json")));
		String backupTree = describeTree(backup);
		assertFalse(backupTree.contains("Singleplayer"), backupTree);
		assertTrue(Files.readString(backup.resolve("readme.txt")).contains("Rename .minecraft/wwaypoints_old"));
		assertEquals(SaveMigration.CURRENT_SAVE_MIGRATION_VERSION, config.saveMigrationVersion);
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
			  "formatVersion": 1,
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

		SaveMigration.ensureOldDataBackupIfNeeded();

		assertFalse(Files.exists(gameDir.resolve("wwaypoints_old")), () -> describeTree(gameDir));
	}

	@Test
	void currentPresetStoreDoesNotReinstallDeletedShippingDefaults() throws Exception {
		Path configDir = gameDir.resolve("wwaypoints").resolve("config");
		Files.createDirectories(configDir);
		Files.writeString(configDir.resolve("wwaypoints_label_presets.json"), """
			{
			  "formatVersion": 1,
			  "myPresets": [
			    {
			      "id": "custom",
			      "name": "Custom",
			      "composition": {
			        "layerOrder": ["icon"],
			        "icon": {
			          "visible": true,
			          "source": "FIRST_LETTER"
			        }
			      },
			      "globals": {},
			      "visibleInLists": true
			    }
			  ]
			}
			""");

		LabelPresetStore.ensureLoaded();

		List<LabelPreset> presets = LabelPresetStore.myPresets();
		List<LabelPreset> normalPresets = normalPresets(presets);
		assertEquals(1, normalPresets.size());
		assertEquals("custom", normalPresets.get(0).id);
		assertNull(normalPresets.get(0).builtInId);
		assertBlockOnlyPinned(presets);
	}

	@Test
	void convertedPresetStoreNormalizesLegacyModernIconDefault() throws Exception {
		Path legacyConfigDir = gameDir.resolve("config");
		Files.createDirectories(legacyConfigDir);
		Files.writeString(legacyConfigDir.resolve("wwaypoints_label_presets.json"), """
			{
			  "formatVersion": 1,
			  "myPresets": [
			    {
			      "id": "old-icon",
			      "name": "Icon",
			      "builtInId": "default.icon",
			      "composition": {
			        "layerOrder": ["icon", "distance"],
			        "icon": {
			          "visible": true,
			          "source": "BLOCK",
			          "iconId": "minecraft:grass_block",
			          "scale": 1.0,
			          "squareBackground": true,
			          "style": {
			            "opacityPercent": 90,
			            "paddingPercent": 10,
			            "backgroundEnabled": false,
			            "shadowEnabled": true,
			            "shadowOpacityPercent": 70
			          }
			        },
			        "distance": {
			          "visible": true,
			          "alwaysShow": true,
			          "scale": 0.65,
			          "style": {
			            "opacityPercent": 80,
			            "paddingPercent": 6,
			            "backgroundEnabled": false,
			            "shadowEnabled": true,
			            "shadowOpacityPercent": 70
			          }
			        }
			      },
			      "globals": {},
			      "visibleInLists": true
			    }
			  ]
			}
			""");

		LabelPresetStore.ensureLoaded();

		LabelPreset icon = LabelPresetStore.myPresets().stream()
			.filter(p -> "builtin.icon".equals(p.builtInId))
			.findFirst()
			.orElse(null);
		assertNotNull(icon);
		assertEquals("old-icon", icon.id);
		assertTrue(LabelCompositions.equals(BuiltInPresets.compositionFor("builtin.icon"), icon.composition));
		assertEquals(IconElement.Source.FIRST_LETTER, icon.composition.icon.source);
		assertTrue(icon.composition.distance.showOnlyWhenFacing);
		assertEquals(0.75f, icon.composition.distance.scale);
		for (String builtInId : BuiltInPresets.DEFAULT_INSTALLED) {
			assertTrue(LabelPresetStore.myPresets().stream().anyMatch(p -> builtInId.equals(p.builtInId)), builtInId);
		}
		assertTrue(Files.exists(gameDir.resolve("wwaypoints").resolve("config").resolve("wwaypoints_label_presets.json")));
	}

	@Test
	void currentWaypointRepairDoesNotReinstallDeletedMatchingBuiltIn() throws Exception {
		Path configDir = gameDir.resolve("wwaypoints").resolve("config");
		Files.createDirectories(configDir);
		Files.writeString(configDir.resolve("wwaypoints_label_presets.json"), """
			{
			  "formatVersion": 1,
			  "myPresets": [
			    {
			      "id": "plain-icon",
			      "name": "Icon",
			      "builtInId": "builtin.icon",
			      "composition": {
			        "layerOrder": ["icon", "distance"],
			        "icon": {
			          "visible": true,
			          "source": "FIRST_LETTER",
			          "style": {}
			        },
			        "distance": {
			          "visible": true,
			          "showOnlyWhenFacing": true,
			          "scale": 0.75,
			          "style": {}
			        },
			        "text": {
			          "visible": false,
			          "style": {}
			        },
			        "shape": {
			          "visible": false,
			          "style": {}
			        }
			      },
			      "globals": {},
			      "visibleInLists": true
			    }
			  ]
		}
		""");
		LabelPresetStore.ensureLoaded();
		List<LabelPreset> presets = LabelPresetStore.myPresets();
		assertEquals(1, normalPresets(presets).size());
		assertBlockOnlyPinned(presets);

		LabelComposition coloredBlock = BuiltInPresets.compositionFor("builtin.icon_colored");
		assertNotNull(coloredBlock);
		assertNotNull(coloredBlock.icon);
		coloredBlock.icon.source = IconElement.Source.BLOCK;
		coloredBlock.icon.iconId = "minecraft:stone";

		Waypoint waypoint = new Waypoint("colored-as-icon", new BlockPos(8, 64, 8), "Colored", 0x4CAEFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setSourcePresetId("plain-icon");
		waypoint.setLabelComposition(coloredBlock);

		assertFalse(WaypointStorage.repairBuiltInPresetReferences(List.of(waypoint)));
		assertEquals("plain-icon", waypoint.getSourcePresetId());
		assertEquals(1, normalPresets(LabelPresetStore.myPresets()).size());
		assertTrue(LabelPresetStore.myPresets().stream().noneMatch(p -> "builtin.icon_colored".equals(p.builtInId)));
	}

	@Test
	void currentWaypointRepairDoesNotUnhideMatchingBuiltIn() {
		LabelPresetStore.ensureLoaded();
		String plainIconId = LabelPresetStore.builtInPresetId("builtin.icon");
		String coloredIconId = LabelPresetStore.builtInPresetId("builtin.icon_colored");
		assertFalse(coloredIconId.isBlank());
		assertTrue(LabelPresetStore.setVisibleInLists(coloredIconId, false));

		LabelComposition coloredBlock = BuiltInPresets.compositionFor("builtin.icon_colored");
		assertNotNull(coloredBlock);
		assertNotNull(coloredBlock.icon);
		coloredBlock.icon.source = IconElement.Source.BLOCK;
		coloredBlock.icon.iconId = "minecraft:stone";

		Waypoint waypoint = new Waypoint("colored-as-icon", new BlockPos(8, 64, 8), "Colored", 0x4CAEFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setSourcePresetId(plainIconId);
		waypoint.setLabelComposition(coloredBlock);

		assertTrue(WaypointStorage.repairBuiltInPresetReferences(List.of(waypoint)));
		assertEquals(coloredIconId, waypoint.getSourcePresetId());
		LabelPreset colored = LabelPresetStore.findById(coloredIconId);
		assertNotNull(colored);
		assertFalse(colored.visibleInLists);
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
			  "formatVersion": 1,
			  "myPresets": []
			}
			""");

		SaveMigration.ensureOldDataBackupIfNeeded();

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
		assertEquals("initial", loaded.groupsById().get("group").getMemberIds().get(0));
		assertEquals("group", loaded.foldersById().get("folder").getMemberIds().get(0));
	}

	@Test
	void repairsPlainIconReferenceWithColoredBuiltInComposition() {
		LabelPresetStore.ensureLoaded();
		String plainIconId = LabelPresetStore.builtInPresetId("builtin.icon");
		LabelComposition coloredBlock = BuiltInPresets.compositionFor("builtin.icon_colored");
		assertNotNull(coloredBlock);
		assertNotNull(coloredBlock.icon);
		coloredBlock.icon.source = IconElement.Source.BLOCK;
		coloredBlock.icon.iconId = "minecraft:stone";

		Waypoint waypoint = new Waypoint("colored-as-icon", new BlockPos(8, 64, 8), "Colored", 0x4CAEFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setSourcePresetId(plainIconId);
		waypoint.setLabelComposition(coloredBlock);

		assertTrue(WaypointStorage.repairBuiltInPresetReferences(List.of(waypoint)));
		LabelPreset repaired = LabelPresetStore.findById(waypoint.getSourcePresetId());
		assertNotNull(repaired);
		assertEquals("builtin.icon_colored", repaired.builtInId);
		assertTrue(repaired.visibleInLists);
		assertTrue(waypoint.hasLabelComposition());
		assertEquals(IconElement.Source.BLOCK, waypoint.getLabelComposition().icon.source);
		assertEquals("minecraft:stone", waypoint.getLabelComposition().icon.iconId);
	}

	@Test
	void repairsInitialAndCustomIconCompositionsToInstalledIconPreset() {
		LabelPresetStore.ensureLoaded();
		String iconPresetId = LabelPresetStore.builtInPresetId("builtin.icon");

		Waypoint initial = new Waypoint("initial", new BlockPos(8, 64, 8), "Initial", 0x4CAEFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		initial.setLabelType(Waypoint.LabelType.STYLIST);
		initial.setLabelComposition(BuiltInPresets.compositionFor("builtin.icon"));

		LabelComposition customIcon = BuiltInPresets.compositionFor("builtin.icon");
		assertNotNull(customIcon);
		assertNotNull(customIcon.icon);
		customIcon.icon.source = IconElement.Source.CUSTOM;
		customIcon.icon.iconId = "minecraft:diamond_block";
		customIcon.icon.customIconFile = "marker.png";
		Waypoint custom = new Waypoint("custom", new BlockPos(9, 64, 9), "Custom", 0x4CAEFF, "minecraft:diamond_block", false, Waypoint.Type.NORMAL);
		custom.setLabelType(Waypoint.LabelType.STYLIST);
		custom.setLabelComposition(customIcon);

		assertTrue(WaypointStorage.repairBuiltInPresetReferences(List.of(initial, custom)));
		assertEquals(iconPresetId, initial.getSourcePresetId());
		assertFalse(initial.hasLabelComposition());
		assertEquals(iconPresetId, custom.getSourcePresetId());
		assertTrue(custom.hasLabelComposition());
		assertEquals(IconElement.Source.CUSTOM, custom.getLabelComposition().icon.source);
		assertEquals("minecraft:diamond_block", custom.getLabelComposition().icon.iconId);
		assertEquals("marker.png", custom.getLabelComposition().icon.customIconFile);
	}

	@Test
	void waypointClipboardPreservesStylistPresetAndIconSource() {
		Waypoint source = new Waypoint("source", new BlockPos(10, 70, -4), "Source", 0xAA8844, "minecraft:stone", false, Waypoint.Type.NORMAL);
		source.setDynamicY(true);
		source.setDynamicYOffset(-1.5);
		source.setDisplayMode(Waypoint.DisplayMode.HIDDEN);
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
		Waypoint pasted = parsed.waypoints().get(0);
		assertTrue(pasted.isDynamicY());
		assertEquals(-1.5, pasted.getDynamicYOffset(), 0.0001);
		assertEquals(Waypoint.DisplayMode.HIDDEN, pasted.getDisplayMode());
		assertFalse(pasted.isHidden());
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
	void waypointStoragePersistsDynamicYWithoutFormatBump() throws Exception {
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "dynamic-demo"));
		Waypoint waypoint = new Waypoint("dynamic", new BlockPos(12, 70, -9), "Dynamic", 0x3366AA, "minecraft:stone", false, Waypoint.Type.NORMAL);
		waypoint.setDynamicY(true);
		waypoint.setDynamicYOffset(-1);

		WaypointStorage.save(
			"ignored",
			WaypointStorage.DimensionKey.OVERWORLD,
			List.of(waypoint),
			Map.of(),
			Map.of(),
			Map.of(),
			Set.of(),
			Set.of()
		);

		Path saved = gameDir.resolve("wwaypoints").resolve("Worlds").resolve("Singleplayer").resolve("dynamic-demo").resolve("minecraft_overworld.json");
		String json = Files.readString(saved);
		assertTrue(json.contains("\"format\": 10"));
		assertTrue(json.contains("\"dynamicY\": true"));
		assertTrue(json.contains("\"dynamicYOffset\": -1"));

		WaypointStorage.LoadResult loaded = WaypointStorage.load("ignored", WaypointStorage.DimensionKey.OVERWORLD);
		assertEquals(1, loaded.waypoints().size());
		assertTrue(loaded.waypoints().get(0).isDynamicY());
		assertEquals(-1.0, loaded.waypoints().get(0).getDynamicYOffset(), 0.0001);
		assertEquals("12 ~-1 -9", loaded.waypoints().get(0).getPositionLabel());
	}

	@Test
	void waypointStoragePersistsNoRenderDisplayModeWithoutHidingRow() throws Exception {
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "no-render-demo"));
		Waypoint waypoint = new Waypoint("hidden-mode", new BlockPos(12, 70, -9), "No Render", 0x3366AA, "minecraft:stone", false, Waypoint.Type.NORMAL);
		waypoint.setDisplayMode(Waypoint.DisplayMode.HIDDEN);

		WaypointStorage.save(
			"ignored",
			WaypointStorage.DimensionKey.OVERWORLD,
			List.of(waypoint),
			Map.of(),
			Map.of(),
			Map.of(),
			Set.of(),
			Set.of()
		);

		Path saved = gameDir.resolve("wwaypoints").resolve("Worlds").resolve("Singleplayer").resolve("no-render-demo").resolve("minecraft_overworld.json");
		String json = Files.readString(saved);
		assertTrue(json.contains("\"format\": 10"));
		assertTrue(json.contains("\"mode\": \"hidden\""));
		assertTrue(json.contains("\"hidden\": false"));

		WaypointStorage.LoadResult loaded = WaypointStorage.load("ignored", WaypointStorage.DimensionKey.OVERWORLD);
		assertEquals(1, loaded.waypoints().size());
		Waypoint loadedWaypoint = loaded.waypoints().get(0);
		assertEquals(Waypoint.DisplayMode.HIDDEN, loadedWaypoint.getDisplayMode());
		assertFalse(loadedWaypoint.isHidden());
	}

	@Test
	void legacyHiddenDisplayModeMigratesToHiddenFlag() throws Exception {
		Path world = gameDir.resolve("wwaypoints").resolve("worlds").resolve("legacy-hidden");
		Files.createDirectories(world);
		Files.writeString(world.resolve("overworld.json"), """
			{
			  "version": 9,
			  "waypoints": [
			    {"id":"legacy","type":"NORMAL","name":"Legacy Hidden","x":1,"y":64,"z":1,"iconId":"minecraft:stone","displayMode":"HIDDEN","labelType":"ICON"}
			  ]
			}
			""");

		WaypointStorage.LoadResult loaded = WaypointStorage.load("legacy-hidden", WaypointStorage.DimensionKey.OVERWORLD);

		assertEquals(1, loaded.waypoints().size());
		Waypoint waypoint = loaded.waypoints().get(0);
		assertTrue(waypoint.isHidden());
		assertEquals(Waypoint.DisplayMode.BOTH, waypoint.getDisplayMode());
	}

	@Test
	void waypointStoragePersistsFolderKeybindWithoutFormatBump() throws Exception {
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "folder-keybind-demo"));
		Waypoint folder = new Waypoint("folder", BlockPos.ZERO, "Folder", 0x3366AA, "minecraft:barrel", false, Waypoint.Type.FOLDER);
		folder.setFolderNavigationKeybind("key.keyboard.j");
		FolderData folderData = new FolderData("folder");

		WaypointStorage.save(
			"ignored",
			WaypointStorage.DimensionKey.OVERWORLD,
			List.of(folder),
			Map.of(),
			Map.of(),
			Map.of("folder", folderData),
			Set.of(),
			Set.of()
		);

		Path saved = gameDir.resolve("wwaypoints").resolve("Worlds").resolve("Singleplayer").resolve("folder-keybind-demo").resolve("minecraft_overworld.json");
		String json = Files.readString(saved);
		assertTrue(json.contains("\"format\": 10"));
		assertTrue(json.contains("\"folderKeybind\": \"key.keyboard.j\""));

		WaypointStorage.LoadResult loaded = WaypointStorage.load("ignored", WaypointStorage.DimensionKey.OVERWORLD);
		assertEquals(1, loaded.waypoints().size());
		assertEquals("key.keyboard.j", loaded.waypoints().get(0).getFolderNavigationKeybind());
	}

	@Test
	void waypointStoragePersistsSharedFolderDraftMarkerWithoutFormatBump() throws Exception {
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "shared-folder-draft-demo"));
		Waypoint folder = new Waypoint("shared-folder", BlockPos.ZERO, "Shared Folder", 0xFFC043, "minecraft:barrel", false, Waypoint.Type.FOLDER);
		SharedFolderDraftService.mark(folder);

		WaypointStorage.save(
			"ignored",
			WaypointStorage.DimensionKey.OVERWORLD,
			List.of(folder),
			Map.of(),
			Map.of(),
			Map.of("shared-folder", new FolderData("shared-folder")),
			Set.of(),
			Set.of()
		);

		Path saved = gameDir.resolve("wwaypoints").resolve("Worlds").resolve("Singleplayer")
			.resolve("shared-folder-draft-demo").resolve("minecraft_overworld.json");
		String json = Files.readString(saved);
		assertTrue(json.contains("\"format\": 10"));
		assertTrue(json.contains("\"icon\": \"wwaypoints:shared_folder_draft\""));

		WaypointStorage.LoadResult loaded = WaypointStorage.load("ignored", WaypointStorage.DimensionKey.OVERWORLD);
		assertEquals(1, loaded.waypoints().size());
		assertTrue(SharedFolderDraftService.isDraft(loaded.waypoints().get(0)));
	}

	@Test
	void invalidBackupsDoNotDisplaceLoadableBackup() throws Exception {
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "demo"));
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

	private static List<LabelPreset> normalPresets(List<LabelPreset> presets) {
		return presets.stream()
			.filter(preset -> !LabelPresetStore.isBlockOnlyPreset(preset))
			.toList();
	}

	private static void assertBlockOnlyPinned(List<LabelPreset> presets) {
		assertFalse(presets.isEmpty());
		LabelPreset last = presets.get(presets.size() - 1);
		assertTrue(LabelPresetStore.isBlockOnlyPreset(last));
		assertFalse(last.visibleInLists);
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
