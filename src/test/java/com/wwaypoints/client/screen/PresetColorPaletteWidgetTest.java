package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PresetColorPaletteWidgetTest {
	@Test
	void widePaletteUsesTenSlotsAndDefaultSpacing() {
		PresetColorPaletteWidget.PaletteLayout layout = PresetColorPaletteWidget.layout(10, 20, 220, 20);

		assertEquals(3, layout.gap());
		assertEquals(10 * layout.size() + 9 * layout.gap(), layout.stripWidth());
		assertTrue(layout.startX() >= 10);
		assertTrue(layout.startX() + layout.stripWidth() <= 230);
	}

	@Test
	void narrowPaletteShrinksSpacingWithoutOverflowing() {
		PresetColorPaletteWidget.PaletteLayout layout = PresetColorPaletteWidget.layout(10, 20, 80, 18);

		assertEquals(1, layout.gap());
		assertTrue(layout.size() >= 3);
		assertTrue(layout.startX() >= 10);
		assertTrue(layout.startX() + layout.stripWidth() <= 90);
	}

	@Test
	void normalPaletteSlotMapsEyedropperToNativePhysicalPixels() {
		assertEquals(8, PresetColorPaletteWidget.customIconSize(18, 2.0f));
		assertEquals(11, PresetColorPaletteWidget.customIconSize(18, 3.0f));
	}

	@Test
	void firstColorControlStartsInsideScrollableViewport() {
		assertEquals(104, SettingsComposerPresetColorControls.firstControlY(100, 104));
		assertEquals(108, SettingsComposerPresetColorControls.firstControlY(108, 104));
	}
}
