package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class WaypointLabelPresetServiceTest {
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
	void applyDefaultLabelPresetRepairsMissingDefaultAndAppliesPresetStyle() {
		LabelPresetStore.ensureLoaded();
		ModConfig.TypeDefaults defaults = new ModConfig.TypeDefaults();
		defaults.defaultLabelPresetId = "missing";
		LabelPreset preset = LabelPresetStore.defaultPreset();
		assertNotNull(preset);
		preset.blockRender = false;
		preset.blockThroughWalls = true;
		preset.outlineOpacityPercent = 31;
		preset.fillOpacityPercent = 47;
		preset.outlineThickness = 2.5f;
		Waypoint waypoint = waypoint(Waypoint.Type.NORMAL);
		waypoint.setDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
		AtomicInteger saves = new AtomicInteger();

		assertTrue(WaypointLabelPresetService.applyDefaultLabelPreset(waypoint, defaults, saves::incrementAndGet));

		assertEquals(1, saves.get());
		assertFalse(defaults.defaultLabelPresetId.isBlank());
		assertEquals(defaults.defaultLabelPresetId, waypoint.getSourcePresetId());
		assertEquals(Waypoint.LabelType.STYLIST, waypoint.getLabelType());
		assertEquals(Waypoint.DisplayMode.LABEL_ONLY, waypoint.getDisplayMode());
		assertTrue(waypoint.hasRenderThroughWallsOverride());
		assertTrue(waypoint.getRenderThroughWallsOverride());
		assertEquals(31, waypoint.getOutlineOpacityPercentOverride());
		assertEquals(47, waypoint.getFillOpacityPercentOverride());
		assertEquals(2.5f, waypoint.getOutlineThicknessOverride());
		assertNotNull(waypoint.getLabelComposition());
		assertNull(waypoint.getLabelGlobals());

		preset = LabelPresetStore.findById(defaults.defaultLabelPresetId);
		assertNotNull(preset);
		assertNotSame(preset.composition, waypoint.getLabelComposition());
	}

	@Test
	void applyingPresetToCreateDefaultsCopiesBlockProperties() {
		LabelPreset preset = new LabelPreset("preset", "Preset", null, new LabelComposition(), new LabelGlobals());
		preset.blockRender = false;
		preset.blockThroughWalls = true;
		preset.outlineOpacityPercent = 19;
		preset.fillOpacityPercent = 53;
		preset.outlineThickness = 3.25f;
		ModConfig.TypeDefaults defaults = new ModConfig.TypeDefaults();

		WaypointLabelPresetService.applyPresetBlockPropertiesToDefaults(defaults, preset);

		assertEquals(Waypoint.DisplayMode.LABEL_ONLY, defaults.displayMode);
		assertTrue(defaults.blockThroughWalls);
		assertEquals(19, defaults.outlineOpacityPercent);
		assertEquals(53, defaults.fillOpacityPercent);
		assertEquals(3.25f, defaults.outlineThickness);
	}

	@Test
	void folderClearsPresetBackedStyleWithoutSaving() {
		Waypoint folder = waypoint(Waypoint.Type.FOLDER);
		folder.setSourcePresetId("preset");
		folder.setLabelComposition(new LabelComposition());
		ModConfig.TypeDefaults defaults = new ModConfig.TypeDefaults();
		defaults.defaultLabelPresetId = "preset";
		AtomicInteger saves = new AtomicInteger();

		assertFalse(WaypointLabelPresetService.applyDefaultLabelPreset(folder, defaults, saves::incrementAndGet));

		assertEquals(0, saves.get());
		assertFalse(folder.hasSourcePresetId());
		assertNull(folder.getLabelComposition());
		assertNull(folder.getLabelGlobals());
	}

	@Test
	void effectiveSourcePresetIdPrefersValidWaypointSourceThenDefaultsThenFallback() {
		LabelPresetStore.ensureLoaded();
		String fallback = LabelPresetStore.defaultPresetId();
		assertFalse(fallback.isBlank());

		ModConfig.TypeDefaults defaults = new ModConfig.TypeDefaults();
		defaults.defaultLabelPresetId = fallback;
		Waypoint fromDefaults = waypoint(Waypoint.Type.NORMAL);
		assertEquals(fallback, WaypointLabelPresetService.effectiveSourcePresetId(fromDefaults, type -> defaults, wp -> false));

		Waypoint missingSource = waypoint(Waypoint.Type.NORMAL);
		missingSource.setSourcePresetId("missing");
		assertEquals(fallback, WaypointLabelPresetService.effectiveSourcePresetId(missingSource, type -> null, wp -> false));

		String simple = LabelPresetStore.builtInPresetId("builtin.simple");
		if (simple != null && !simple.isBlank()) {
			Waypoint sourced = waypoint(Waypoint.Type.NORMAL);
			sourced.setSourcePresetId(simple);
			assertEquals(simple, WaypointLabelPresetService.effectiveSourcePresetId(sourced, type -> defaults, wp -> false));
		}
	}

	@Test
	void effectiveSourcePresetIdIgnoresFoldersAndSystemWaypoints() {
		LabelPresetStore.ensureLoaded();
		String fallback = LabelPresetStore.defaultPresetId();
		ModConfig.TypeDefaults defaults = new ModConfig.TypeDefaults();
		defaults.defaultLabelPresetId = fallback;

		assertNull(WaypointLabelPresetService.effectiveSourcePresetId(waypoint(Waypoint.Type.FOLDER), type -> defaults, wp -> false));
		assertNull(WaypointLabelPresetService.effectiveSourcePresetId(waypoint(Waypoint.Type.NORMAL), type -> defaults, wp -> true));

		Waypoint death = waypoint(Waypoint.Type.NORMAL);
		death.setDeathWaypoint(true);
		assertNull(WaypointLabelPresetService.effectiveSourcePresetId(death, type -> defaults, wp -> false));
	}

	@Test
	void addPresetChoiceIfValidSkipsSyntheticMultipleLabelAndDuplicateIds() {
		ArrayList<LabelPreset> choices = new ArrayList<>();
		LabelPreset valid = new LabelPreset("one", "One", null, null, null);
		LabelPreset duplicate = new LabelPreset("one", "Duplicate", null, null, null);
		LabelPreset synthetic = new LabelPreset("multi", " Multiple presets ", null, null, null);

		WaypointLabelPresetService.addPresetChoiceIfValid(choices, null);
		WaypointLabelPresetService.addPresetChoiceIfValid(choices, new LabelPreset("", "Blank", null, null, null));
		WaypointLabelPresetService.addPresetChoiceIfValid(choices, valid);
		WaypointLabelPresetService.addPresetChoiceIfValid(choices, duplicate);
		WaypointLabelPresetService.addPresetChoiceIfValid(choices, synthetic);

		assertEquals(List.of(valid), choices);
	}

	@Test
	void currentSourcePresetRequiresBulkSelectionToSharePreset() {
		LabelPresetStore.ensureLoaded();
		String fallback = LabelPresetStore.defaultPresetId();
		String simple = LabelPresetStore.builtInPresetId("builtin.simple");
		assertFalse(fallback.isBlank());

		Waypoint first = waypoint(Waypoint.Type.NORMAL);
		Waypoint second = waypoint(Waypoint.Type.NORMAL);
		first.setSourcePresetId(fallback);
		second.setSourcePresetId(fallback);

		LabelPreset shared = WaypointLabelPresetService.currentSourcePreset(
			List.of(first, second),
			null,
			null,
			false,
			wp -> wp.getSourcePresetId()
		);
		assertNotNull(shared);
		assertEquals(fallback, shared.id);

		if (simple != null && !simple.isBlank() && !simple.equals(fallback)) {
			second.setSourcePresetId(simple);
			assertNull(WaypointLabelPresetService.currentSourcePreset(
				List.of(first, second),
				null,
				null,
				false,
				wp -> wp.getSourcePresetId()
			));
		}
	}

	@Test
	void currentSourcePresetFallsBackForCreateDefaultsAndCanUpdateThem() {
		LabelPresetStore.ensureLoaded();
		String fallback = LabelPresetStore.defaultPresetId();
		ModConfig.TypeDefaults defaults = new ModConfig.TypeDefaults();
		defaults.defaultLabelPresetId = "missing";

		LabelPreset preset = WaypointLabelPresetService.currentSourcePreset(
			null,
			null,
			defaults,
			true,
			wp -> null
		);

		assertNotNull(preset);
		assertEquals(fallback, preset.id);
		assertEquals(fallback, defaults.defaultLabelPresetId);
	}

	@Test
	void specialPresetLabelMatchesSystemWaypointLabels() {
		Waypoint death = waypoint(Waypoint.Type.NORMAL);
		death.setDeathWaypoint(true);
		assertEquals("Death", WaypointLabelPresetService.specialPresetLabel(death, wp -> false));

		Waypoint autoPick = waypoint(Waypoint.Type.NORMAL);
		assertEquals("Autopick", WaypointLabelPresetService.specialPresetLabel(autoPick, wp -> true));
		assertNull(WaypointLabelPresetService.specialPresetLabel(waypoint(Waypoint.Type.FOLDER), wp -> true));
	}

	@Test
	void bulkWaypointStyleStatusReportsSharedAndMixedPresetStates() {
		LabelPresetStore.ensureLoaded();
		String fallback = LabelPresetStore.defaultPresetId();
		String simple = LabelPresetStore.builtInPresetId("builtin.simple");
		assertFalse(fallback.isBlank());

		Waypoint first = waypoint(Waypoint.Type.NORMAL);
		Waypoint second = waypoint(Waypoint.Type.NORMAL);
		first.setSourcePresetId(fallback);
		second.setSourcePresetId(fallback);
		LabelPreset fallbackPreset = LabelPresetStore.findById(fallback);
		assertNotNull(fallbackPreset);
		assertEquals(
			fallbackPreset.name,
			WaypointLabelPresetService.bulkWaypointStyleStatus(List.of(first, second), true, Waypoint::getSourcePresetId, wp -> false)
		);

		if (simple != null && !simple.isBlank() && !simple.equals(fallback)) {
			second.setSourcePresetId(simple);
			assertEquals(
				"Multiple presets",
				WaypointLabelPresetService.bulkWaypointStyleStatus(List.of(first, second), true, Waypoint::getSourcePresetId, wp -> false)
			);
		}
		assertNull(WaypointLabelPresetService.bulkWaypointStyleStatus(List.of(first), false, Waypoint::getSourcePresetId, wp -> false));
	}

	@Test
	void draftLabelDiffersFromPresetRequiresTouchedDraftAndDetectsCompositionOrGlobalsDiffs() {
		LabelComposition presetComposition = new LabelComposition();
		LabelGlobals presetGlobals = new LabelGlobals();
		LabelPreset preset = new LabelPreset("preset", "Preset", null, presetComposition, presetGlobals);

		assertFalse(WaypointLabelPresetService.draftLabelDiffersFromPreset(false, new LabelComposition(), null, preset));
		assertFalse(WaypointLabelPresetService.draftLabelDiffersFromPreset(true, null, null, preset));
		assertTrue(WaypointLabelPresetService.draftLabelDiffersFromPreset(true, new LabelComposition(), null, null));

		LabelComposition matchingComposition = LabelCompositions.deepCopy(presetComposition);
		assertFalse(WaypointLabelPresetService.draftLabelDiffersFromPreset(true, matchingComposition, LabelGlobals.copy(presetGlobals), preset));

		LabelGlobals changedGlobals = LabelGlobals.copy(presetGlobals);
		changedGlobals.textShadowOpacityPercent = presetGlobals.textShadowOpacityPercent + 1;
		assertTrue(WaypointLabelPresetService.draftLabelDiffersFromPreset(true, matchingComposition, changedGlobals, preset));
	}

	@Test
	void effectiveStyleCompositionFallsBackToConfigThenBuiltInDefault() {
		ModConfig config = new ModConfig();
		config.defaultLabelComposition = null;

		LabelComposition fromConfig = WaypointLabelPresetService.effectiveStyleComposition(null, config);
		assertNotNull(fromConfig);
		assertSame(config.defaultLabelComposition, fromConfig);

		LabelComposition withoutConfig = WaypointLabelPresetService.effectiveStyleComposition(null, null);
		assertNotNull(withoutConfig);
		assertNotNull(withoutConfig.icon);
	}

	@Test
	void effectiveStyleGlobalsFallsBackToConfigValues() {
		ModConfig config = new ModConfig();
		config.showDistance = false;
		config.labelContentScale = 1.75f;

		LabelGlobals globals = WaypointLabelPresetService.effectiveStyleGlobals(null, config);

		assertNotNull(globals);
		assertFalse(globals.showDistance);
		assertEquals(1.75f, globals.labelContentScale);
	}

	@Test
	void iconHelpersPreserveVisibilityAndSourceFallbackRules() {
		LabelComposition composition = new LabelComposition();
		assertFalse(WaypointLabelPresetService.hasVisibleIconLayer(composition));
		composition.icon = new IconElement();
		composition.icon.visible = true;
		assertTrue(WaypointLabelPresetService.hasVisibleIconLayer(composition));

		assertEquals(IconElement.Source.FIRST_LETTER, WaypointLabelPresetService.iconSourceOrDefault(null));
		assertEquals(IconElement.Source.FIRST_LETTER, WaypointLabelPresetService.iconSourceOrDefault(composition.icon));
		composition.icon.source = IconElement.Source.BLOCK;
		assertEquals(IconElement.Source.BLOCK, WaypointLabelPresetService.iconSourceOrDefault(composition.icon));
	}

	@Test
	void currentQuickIconSourceUsesWaypointThenDraftThenPresetThenDefault() {
		IconElement waypointIcon = new IconElement();
		waypointIcon.source = IconElement.Source.BLOCK;
		LabelComposition draft = new LabelComposition();
		draft.icon = new IconElement();
		draft.icon.source = IconElement.Source.FIRST_LETTER;
		LabelComposition presetComposition = new LabelComposition();
		presetComposition.icon = new IconElement();
		presetComposition.icon.source = IconElement.Source.BLOCK;
		LabelPreset preset = new LabelPreset("preset", "Preset", null, presetComposition, new LabelGlobals());

		assertSame(waypointIcon, WaypointLabelPresetService.currentQuickIconElement(waypointIcon, draft, preset));
		assertSame(draft.icon, WaypointLabelPresetService.currentQuickIconElement(null, draft, preset));
		assertSame(presetComposition.icon, WaypointLabelPresetService.currentQuickIconElement(null, null, preset));
		assertNull(WaypointLabelPresetService.currentQuickIconElement(null, null, null));

		assertEquals(IconElement.Source.BLOCK, WaypointLabelPresetService.currentQuickIconSource(waypointIcon, draft, preset));
		assertEquals(IconElement.Source.FIRST_LETTER, WaypointLabelPresetService.currentQuickIconSource(null, draft, preset));
		assertEquals(IconElement.Source.BLOCK, WaypointLabelPresetService.currentQuickIconSource(null, null, preset));
		assertEquals(IconElement.Source.FIRST_LETTER, WaypointLabelPresetService.currentQuickIconSource(null, null, null));
	}

	@Test
	void bulkIconSourcesDeduplicatesAndSkipsFolders() {
		Waypoint first = waypoint(Waypoint.Type.NORMAL);
		Waypoint second = waypoint(Waypoint.Type.NORMAL);
		Waypoint folder = waypoint(Waypoint.Type.FOLDER);
		IconElement block = new IconElement();
		block.source = IconElement.Source.BLOCK;
		IconElement letter = new IconElement();
		letter.source = IconElement.Source.FIRST_LETTER;

		List<IconElement.Source> sources = WaypointLabelPresetService.bulkIconSources(
			List.of(first, second, folder),
			wp -> wp == first ? block : letter
		);

		assertEquals(List.of(IconElement.Source.BLOCK, IconElement.Source.FIRST_LETTER), sources);
		assertTrue(WaypointLabelPresetService.bulkIconSources(null, wp -> block).isEmpty());
	}

	@Test
	void bulkIconPreviewTargetsSkipFoldersAndPreviewRotatesBySecond() {
		Waypoint first = waypoint(Waypoint.Type.NORMAL);
		Waypoint second = waypoint(Waypoint.Type.NORMAL);
		Waypoint folder = waypoint(Waypoint.Type.FOLDER);
		List<Waypoint> targets = WaypointLabelPresetService.bulkIconPreviewTargets(List.of(folder, first, second));

		assertEquals(List.of(first, second), targets);
		assertEquals(first, WaypointLabelPresetService.bulkIconPreviewWaypoint(targets, 0L));
		assertEquals(second, WaypointLabelPresetService.bulkIconPreviewWaypoint(targets, 1000L));
		assertEquals(first, WaypointLabelPresetService.bulkIconPreviewWaypoint(targets, 2000L));
		assertNull(WaypointLabelPresetService.bulkIconPreviewWaypoint(List.of(), 0L));
	}

	private static Waypoint waypoint(Waypoint.Type type) {
		return new Waypoint("id", BlockPos.ZERO, "Waypoint", 0xFFFFFF, "minecraft:stone", false, type);
	}
}
