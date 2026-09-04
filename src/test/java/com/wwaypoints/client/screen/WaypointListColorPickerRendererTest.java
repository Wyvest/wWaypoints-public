package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListColorPickerRendererTest {
	@Test
	void narrowSwatchesFitEyedropperAndIndicatorInsideLabelCard() {
		int availableRowWidth = 254;
		int size = WaypointListColorPickerRenderer.swatchSizeForAvailable(false, availableRowWidth, true);

		assertTrue(WaypointListColorPickerRenderer.swatchStripWidth(WaypointListScreen.QUICK_COLOR_SWATCH_COUNT, size, false, true) <= availableRowWidth);
	}

	@Test
	void veryNarrowLargeSwatchesShrinkEnoughToFitLabelCard() {
		int availableRowWidth = 160;
		int size = WaypointListColorPickerRenderer.swatchSizeForAvailable(false, availableRowWidth, true);

		assertTrue(size <= 12);
		assertTrue(WaypointListColorPickerRenderer.swatchStripWidth(WaypointListScreen.QUICK_COLOR_SWATCH_COUNT, size, false, true) <= availableRowWidth);
	}

	@Test
	void largeNarrowIndicatorStretchesToRemainingRowWidth() {
		int availableRowWidth = 254;
		int size = WaypointListColorPickerRenderer.swatchSizeForAvailable(false, availableRowWidth, true);
		int indicatorOffset = WaypointListScreen.QUICK_COLOR_SWATCH_COUNT * (size + WaypointListColorPickerRenderer.swatchGap(false, true)) + 2 + size + 3;

		assertEquals(availableRowWidth - indicatorOffset, WaypointListColorPickerRenderer.indicatorWidthForAvailable(false, size, true, availableRowWidth, indicatorOffset));
	}

	@Test
	void wideSwatchesKeepFullColorIndicator() {
		int detailsWidth = 560;
		int size = WaypointListColorPickerRenderer.swatchSize(true, detailsWidth, 284, true);

		assertTrue(size >= 20);
		assertEquals(24, size);
	}

	@Test
	void compactSwatchesKeepExistingSpacingFormula() {
		assertEquals(5, WaypointListColorPickerRenderer.swatchGap(false, false));
		assertEquals(20, WaypointListColorPickerRenderer.swatchSize(false, 560, 284, false));
	}

	@Test
	void swatchSelectionComparesMaskedRgbLikeTheMenu() {
		assertTrue(WaypointListColorPickerRenderer.swatchMatches(0xFF12ABCD, 0x12ABCD));
		assertFalse(WaypointListColorPickerRenderer.swatchMatches(0x12ABCD, 0x12ABCF));
	}

	@Test
	void whiteSwatchAlwaysHasAnOpaqueAlphaChannel() {
		assertEquals(0xFFFFFFFF, WaypointListColorPickerRenderer.swatchFillArgb(0xFFFFFF, false));
		assertEquals(0xFFFFFFFF, WaypointListColorPickerRenderer.swatchFillArgb(0xFFFFFFFF, false));
	}

	@Test
	void narrowOpacityRowsKeepValueAndPercentInsideBounds() {
		WaypointListColorPickerRenderer.OpacityRowLayout layout = WaypointListColorPickerRenderer.opacityRowLayout(100, 40, 150, 10, true);

		assertTrue(layout.headerX() >= 100);
		assertTrue(layout.headerX() + layout.headerW() < layout.valueX());
		assertTrue(layout.valueX() + layout.valueW() < layout.percentX());
		assertTrue(layout.percentX() + layout.percentW() <= 250);
		assertTrue(layout.rowRight() <= 250);
	}
}
