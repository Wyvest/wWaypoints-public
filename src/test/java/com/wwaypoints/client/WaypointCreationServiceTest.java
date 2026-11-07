package com.wwaypoints.client;

import com.google.gson.JsonParser;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class WaypointCreationServiceTest {
	@TempDir Path gameDir;
	@BeforeEach void setUp() { ModPaths.setGameDirOverrideForTests(gameDir); LabelPresetStore.resetForTests(); }
	@AfterEach void tearDown() { LabelPresetStore.resetForTests(); ModPaths.setGameDirOverrideForTests(null); }

	@Test void creationUsesPresetBlockPropertiesAndWorldIcon() {
		LabelPreset preset = LabelPresetStore.defaultPreset();
		assertNotNull(preset);
		preset.blockThroughWalls = true;
		preset.outlineOpacityPercent = 37;
		preset.fillOpacityPercent = 16;
		preset.outlineThickness = 2.25F;
		Waypoint waypoint = waypoint();
		WaypointCreationService.initializeNewWaypoint(BlockPos.ZERO, waypoint, null, pos -> "minecraft:stone");
		assertEquals(preset.id, waypoint.getSourcePresetId());
		assertTrue(waypoint.getRenderThroughWallsOverride());
		assertEquals(37, waypoint.getOutlineOpacityPercentOverride());
		assertEquals(16, waypoint.getFillOpacityPercentOverride());
		assertEquals(2.25F, waypoint.getOutlineThicknessOverride());
		assertEquals("minecraft:stone", waypoint.getIconId());
	}

	@Test void blockOnlyDraftKeepsBlocksWithoutCreatingALabelBinding() {
		LabelPresetStore.ensureLoaded();
		LabelPreset preset = LabelPresetStore.findById(LabelPresetStore.BLOCK_ONLY_PRESET_ID);
		preset.blockThroughWalls = true;
		preset.outlineOpacityPercent = 62;
		assertNotNull(preset);
		WaypointCreationStyle draft = WaypointCreationStyle.fromPreset(preset);
		WaypointCreationStyle copied = new WaypointCreationStyle();
		WaypointLabelPresetService.applyPresetBlockPropertiesToDraft(copied, preset);
		assertEquals(Waypoint.DisplayMode.BLOCK_ONLY, copied.displayMode);
		assertTrue(copied.hiddenLabel);
		assertTrue(draft.hiddenLabel);
		assertEquals(Waypoint.DisplayMode.BLOCK_ONLY, draft.displayMode);
		Waypoint waypoint = waypoint();
		assertTrue(WaypointLabelPresetService.applyCreationPreset(waypoint, draft));
		assertEquals(Waypoint.DisplayMode.BLOCK_ONLY, waypoint.getDisplayMode());
		assertFalse(waypoint.hasSourcePresetId());
		assertNull(waypoint.getLabelComposition());
		assertEquals(62, waypoint.getOutlineOpacityPercentOverride());
	}

	@Test void retiredCreationPreferencesRoundTripWithoutBecomingDraftState() {
		ModConfig config = ConfigStorage.fromJson("{\"singleWaypointDefaults\":{\"defaultLabelPresetId\":\"retired\",\"blockThroughWalls\":true},\"defaultsMode\":\"SEPARATE\"}");
		assertNotNull(config);
		var exported = JsonParser.parseString(ConfigStorage.toJson(config)).getAsJsonObject();
		assertEquals(config.legacySingleWaypointDefaults, exported.get("singleWaypointDefaults"));
		assertEquals("SEPARATE", exported.get("defaultsMode").getAsString());
		WaypointCreationStyle draft = WaypointCreationStyle.fromPreset(LabelPresetStore.defaultPreset());
		assertNotEquals("retired", draft.presetId);
	}

	private static Waypoint waypoint() { return new Waypoint("test", BlockPos.ZERO, "", 0xFFFFFF, "", false, Waypoint.Type.NORMAL); }
}
