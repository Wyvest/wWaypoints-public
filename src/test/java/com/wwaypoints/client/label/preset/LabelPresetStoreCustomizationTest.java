package com.wwaypoints.client.label.preset;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LabelPresetStoreCustomizationTest {
	@Test
	void displayCustomizationIgnoresSourcedCompositionFieldsButExactCustomizationDoesNot() {
		LabelComposition presetComposition = compositionWithIcon(IconElement.Source.FIRST_LETTER, "minecraft:grass_block");
		LabelPreset preset = new LabelPreset("preset", "Preset", null, presetComposition, new LabelGlobals());
		Waypoint waypoint = new Waypoint("waypoint", BlockPos.ZERO, "Waypoint", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		waypoint.setLabelComposition(compositionWithIcon(IconElement.Source.BLOCK, "minecraft:stone"));
		waypoint.setLabelGlobals(LabelGlobals.copy(preset.globals));

		assertFalse(LabelPresetStore.waypointHasDisplayCustomStyle(waypoint, preset));
		assertTrue(LabelPresetStore.waypointHasExactCustomStyle(waypoint, preset));
	}

	@Test
	void missingPresetMakesAnyStoredStyleCustom() {
		Waypoint waypoint = new Waypoint("waypoint", BlockPos.ZERO, "Waypoint", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		waypoint.setLabelComposition(compositionWithIcon(IconElement.Source.BLOCK, "minecraft:stone"));

		assertTrue(LabelPresetStore.waypointHasDisplayCustomStyle(waypoint, null));
		assertTrue(LabelPresetStore.waypointHasExactCustomStyle(waypoint, null));
	}

	@Test
	void noStoredStyleIsNotCustom() {
		Waypoint waypoint = new Waypoint("waypoint", BlockPos.ZERO, "Waypoint", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		LabelPreset preset = new LabelPreset("preset", "Preset", null, compositionWithIcon(IconElement.Source.FIRST_LETTER, "minecraft:grass_block"), new LabelGlobals());

		assertFalse(LabelPresetStore.waypointHasDisplayCustomStyle(waypoint, preset));
		assertFalse(LabelPresetStore.waypointHasExactCustomStyle(waypoint, preset));
	}

	private static LabelComposition compositionWithIcon(IconElement.Source source, String iconId) {
		LabelComposition composition = new LabelComposition();
		composition.icon = new IconElement();
		composition.icon.source = source;
		composition.icon.iconId = iconId;
		return composition;
	}
}
