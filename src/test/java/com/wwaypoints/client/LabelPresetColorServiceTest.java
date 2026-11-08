package com.wwaypoints.client;

import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LabelPresetColorServiceTest {
	@Test
	void nullAndInheritRulesNormalizeToRandom() {
		assertEquals(ModConfig.DefaultColorRule.RANDOM, LabelPresetColorService.normalizedRule(null));
		LabelPreset preset = preset();
		preset.colorRule = null;
		assertEquals(ModConfig.DefaultColorRule.RANDOM, LabelPresetColorService.normalizedRule(preset));
		preset.colorRule = ModConfig.DefaultColorRule.INHERIT;
		assertEquals(ModConfig.DefaultColorRule.RANDOM, LabelPresetColorService.normalizedRule(preset));
	}

	@Test
	void randomPreviewUsesStableBlue() {
		LabelPreset preset = preset();
		preset.colorRule = ModConfig.DefaultColorRule.RANDOM;
		preset.fixedColorRgb = 0x123456;

		assertEquals(0x4CAEFF, LabelPresetColorService.previewRgb(preset));
	}

	@Test
	void fixedPreviewAndAssignmentUseMaskedStoredRgbWithoutAdvancingRandom() {
		LabelPreset preset = preset();
		preset.colorRule = ModConfig.DefaultColorRule.FIXED;
		preset.fixedColorRgb = 0xAB123456;
		AtomicInteger calls = new AtomicInteger();

		assertEquals(0x123456, LabelPresetColorService.previewRgb(preset));
		assertEquals(0x123456, LabelPresetColorService.assignmentRgb(preset, () -> {
			calls.incrementAndGet();
			return 0x654321;
		}));
		assertEquals(0, calls.get());
	}

	@Test
	void randomAssignmentConsumesExactlyOneSuppliedColor() {
		LabelPreset preset = preset();
		preset.colorRule = ModConfig.DefaultColorRule.RANDOM;
		AtomicInteger calls = new AtomicInteger();

		assertEquals(0x234567, LabelPresetColorService.assignmentRgb(preset, () -> {
			calls.incrementAndGet();
			return 0xAB234567;
		}));
		assertEquals(1, calls.get());
	}

	@Test
	void applyingRandomPresetToExistingWaypointPreservesItsColor() {
		LabelPreset preset = preset();
		preset.colorRule = ModConfig.DefaultColorRule.RANDOM;
		Waypoint waypoint = new Waypoint("id", BlockPos.ZERO, "Waypoint", 0x13579B, "minecraft:stone", false, Waypoint.Type.NORMAL);

		LabelPresetColorService.applyToExistingWaypoint(waypoint, preset);

		assertEquals(0x13579B, waypoint.getColor());
	}

	@Test
	void applyingFixedPresetToExistingWaypointUsesItsStoredColor() {
		LabelPreset preset = preset();
		preset.colorRule = ModConfig.DefaultColorRule.FIXED;
		preset.fixedColorRgb = 0xAB2468AC;
		Waypoint waypoint = new Waypoint("id", BlockPos.ZERO, "Waypoint", 0x13579B, "minecraft:stone", false, Waypoint.Type.NORMAL);

		LabelPresetColorService.applyToExistingWaypoint(waypoint, preset);

		assertEquals(0x2468AC, waypoint.getColor());
	}

	@Test
	void randomOriginIgnoresRememberedFixedColorAfterSwitchingBackToRandom() {
		LabelPreset preset = preset();
		preset.colorRule = ModConfig.DefaultColorRule.RANDOM;
		LabelPresetColorService.ensureColorOrigin(preset);
		preset.colorRule = ModConfig.DefaultColorRule.FIXED;
		preset.fixedColorRgb = 0x123456;
		assertTrue(LabelPresetColorService.differsFromColorOrigin(preset));

		preset.colorRule = ModConfig.DefaultColorRule.RANDOM;
		assertFalse(LabelPresetColorService.differsFromColorOrigin(preset));
		assertEquals(0x123456, preset.fixedColorRgb);
	}

	@Test
	void fixedOriginDetectsColorChangesAndClearsWhenRestored() {
		LabelPreset preset = preset();
		preset.colorRule = ModConfig.DefaultColorRule.FIXED;
		preset.fixedColorRgb = 0x123456;
		LabelPresetColorService.ensureColorOrigin(preset);
		assertFalse(LabelPresetColorService.differsFromColorOrigin(preset));

		preset.fixedColorRgb = 0x654321;
		assertTrue(LabelPresetColorService.differsFromColorOrigin(preset));
		preset.fixedColorRgb = preset.originFixedColorRgb;
		assertFalse(LabelPresetColorService.differsFromColorOrigin(preset));

		preset.colorRule = ModConfig.DefaultColorRule.RANDOM;
		assertTrue(LabelPresetColorService.differsFromColorOrigin(preset));
	}

	@Test
	void colorOriginComparisonUsesRgbWithoutAlpha() {
		LabelPreset preset = preset();
		preset.colorRule = ModConfig.DefaultColorRule.FIXED;
		preset.originColorRule = ModConfig.DefaultColorRule.FIXED;
		preset.fixedColorRgb = 0xAB123456;
		preset.originFixedColorRgb = 0xCD123456;
		assertFalse(LabelPresetColorService.differsFromColorOrigin(preset));
	}

	@Test
	void legacyCustomColorBecomesAStableRecoverableOrigin() {
		LabelPreset preset = preset();
		preset.colorRule = ModConfig.DefaultColorRule.FIXED;
		preset.fixedColorRgb = 0x123456;
		LabelPresetColorService.ensureColorOrigin(preset);
		preset.colorRule = ModConfig.DefaultColorRule.RANDOM;
		preset.fixedColorRgb = 0x654321;
		LabelPresetColorService.ensureColorOrigin(preset);
		assertEquals(ModConfig.DefaultColorRule.FIXED, preset.originColorRule);
		assertEquals(0x123456, preset.originFixedColorRgb);
	}

	@Test
	void legacyBuiltInColorOriginUsesFactoryRandomAndWhite() {
		LabelPreset preset = preset();
		preset.builtInId = "builtin.text";
		preset.colorRule = ModConfig.DefaultColorRule.FIXED;
		preset.fixedColorRgb = 0x123456;
		LabelPresetColorService.ensureColorOrigin(preset);
		assertEquals(ModConfig.DefaultColorRule.RANDOM, preset.originColorRule);
		assertEquals(0xFFFFFF, preset.originFixedColorRgb);
	}

	private static LabelPreset preset() {
		return new LabelPreset("preset", "Preset", null, null, null);
	}
}
