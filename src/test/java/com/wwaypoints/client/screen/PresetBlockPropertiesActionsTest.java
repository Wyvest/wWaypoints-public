package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PresetBlockPropertiesActionsTest {
	@Test void blockOnlyCanApplyItsChangedAppearanceToOtherPresets() {
		var source = new LabelPreset();
		source.blockOnly = true;
		source.blockRender = false; // Effective Block Only display is always on.
		source.fillOpacityPercent = 37;
		source.outlineOpacityPercent = 84;
		source.outlineThickness = 6.5f;
		source.blockThroughWalls = true;
		var target = new LabelPreset();
		var presets = List.of(source, target);
		var config = new ModConfig();
		assertTrue(PresetBlockPropertiesActions.canApply(source, presets, config));
		assertTrue(PresetBlockPropertiesActions.apply(source, presets, config));
		assertTrue(target.blockRender);
		assertTrue(target.blockThroughWalls);
		assertEquals(37, target.fillOpacityPercent);
		assertEquals(84, target.outlineOpacityPercent);
		assertEquals(6.5f, target.outlineThickness);
		assertFalse(PresetBlockPropertiesActions.canApply(source, presets, config));
	}

	@Test void applyingToBlockOnlyKeepsDisplayOnAndUpdatesAppearance() {
		var source = new LabelPreset();
		source.blockRender = false;
		source.outlineThickness = 7f;
		var target = new LabelPreset();
		target.blockOnly = true;
		var presets = List.of(source, target);
		var config = new ModConfig();
		assertTrue(PresetBlockPropertiesActions.apply(source, presets, config));
		assertTrue(target.blockRender);
		assertEquals(7f, target.outlineThickness);
		assertFalse(PresetBlockPropertiesActions.canApply(source, presets, config));
	}

	@Test void inheritedAndExplicitGlobalValuesAlreadyMatch() {
		var source = new LabelPreset();
		var target = new LabelPreset();
		var config = new ModConfig();
		target.fillOpacityPercent = config.fillOpacityPercent;
		target.outlineOpacityPercent = config.outlineOpacityPercent;
		target.outlineThickness = config.outlineThickness;
		assertFalse(PresetBlockPropertiesActions.canApply(source, List.of(source, target), config));
	}
}
