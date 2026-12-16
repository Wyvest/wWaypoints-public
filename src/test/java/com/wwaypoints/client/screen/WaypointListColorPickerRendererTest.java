package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListColorPickerRendererTest {
	@Test
	void pickerCoversManualButtonArtworkButStaysBelowGlobalMenus() throws IOException {
		String renderer = Files.readString(Path.of("src/client/java/com/wwaypoints/client/screen/WaypointListScreenRenderer.java"));
		int picker = renderer.indexOf("renderExpandedColorPickerOverlay(");
		for (String pass : new String[]{"renderDetailsScrollWidgets(", "renderEyedropperButtonIcon(", "renderOpenLabelEditorIcon(", "renderModeHint("}) {
			int position = renderer.indexOf(pass);
			assertTrue(position >= 0 && position < picker, pass);
		}
		assertTrue(picker < renderer.indexOf("UiDropdown.renderGlobalMenu("));
	}

	@Test
	void pickerCapturesInputAcrossHexFieldAndBottomPadding() {
		for (boolean preset : new boolean[]{false, true}) {
			assertTrue(WaypointListColorPickerRenderer.isMouseOverOverlay(660, 414, true, 599, 276, 116, 14, preset));
			assertTrue(WaypointListColorPickerRenderer.isMouseOverOverlay(660, 429, true, 599, 276, 116, 14, preset));
			assertFalse(WaypointListColorPickerRenderer.isMouseOverOverlay(660, 431, true, 599, 276, 116, 14, preset));
			assertFalse(WaypointListColorPickerRenderer.isMouseOverOverlay(660, 414, false, 599, 276, 116, 14, preset));
		}
	}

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
	void currentColorAndEyedropperUseTheSwatchGrid() {
		int count = WaypointListScreen.QUICK_COLOR_SWATCH_COUNT;
		int size = 20;
		int gap = WaypointListColorPickerRenderer.swatchGap(false, false);

		assertEquals((count + 2) * size + (count + 1) * gap,
			WaypointListColorPickerRenderer.swatchStripWidth(count, size, false, false));
	}

	@Test
	void wideSwatchesKeepFullColorIndicator() {
		int detailsWidth = 560;
		int size = WaypointListColorPickerRenderer.swatchSize(true, detailsWidth, 284, true);

		assertTrue(size >= 20);
		assertEquals(24, size);
	}

	@Test
	void compactSwatchesReserveAnEqualCellForTheCurrentColor() {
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
