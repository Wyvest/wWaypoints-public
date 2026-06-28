package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetailsLayoutMetricsTest {
	@Test
	void createsTwoColumnMetricsFromExistingFormula() {
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(20, 500, 8, 22, false, false, false);

		assertEquals(20, metrics.labelX);
		assertEquals(500, metrics.detailsWidth);
		assertEquals(245, metrics.labelW);
		assertEquals(275, metrics.blockX);
		assertEquals(245, metrics.blockW);
		assertEquals(8, metrics.gap);
		assertEquals(14, metrics.rowInset);
		assertEquals(12, metrics.rowGap);
		assertEquals(112, metrics.labelActionButtonW);
		assertEquals(70, metrics.blockBrowseButtonW);
		assertEquals(22, metrics.blockPreviewW);
		assertEquals(93, metrics.commonDropdownW);
		assertFalse(metrics.wideEditor);
		assertFalse(metrics.commonBulkEditor);
		assertFalse(metrics.folderLikeColorEditor);
	}

	@Test
	void derivesCaptionAndDropdownPositionsFromSharedMetrics() {
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(20, 500, 8, 22, false, false, false);

		assertEquals(34, metrics.captionX());
		assertEquals(217, metrics.captionWidth());
		assertEquals(34, metrics.dropdownX(0));
		assertEquals(34, metrics.primaryDropdownX());
		assertEquals(68, metrics.dropdownX(34));
		assertEquals(139, metrics.dropdownButtonX(0));
		assertEquals(173, metrics.dropdownButtonX(34));
		assertEquals(68, metrics.initialIconPreviewX());
	}

	@Test
	void derivesFullWidthRowMetricsFromPanelWidth() {
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(20, 500, 8, 22, false, false, false);

		assertEquals(30, metrics.fullRowX());
		assertEquals(480, metrics.fullRowWidth());
		assertEquals(160, metrics.fullRowLabelSpace());
	}

	@Test
	void derivesHeaderToggleMetricsFromHeaderBounds() {
		DetailsLayoutMetrics narrow = DetailsLayoutMetrics.from(20, 500, 8, 22, false, false, false);
		DetailsLayoutMetrics wide = DetailsLayoutMetrics.from(20, 500, 8, 22, true, false, false);

		assertEquals(245, narrow.labelHeaderWidth());
		assertEquals(500, wide.labelHeaderWidth());
		assertEquals(216, narrow.headerToggleX(20, 245));
		assertEquals(44, narrow.headerToggleWidth());
	}

	@Test
	void derivesAdvancedFullRowMetrics() {
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(20, 500, 8, 22, false, false, false);

		assertEquals(134, metrics.advancedRowY(100));
		assertEquals(320, metrics.fullRowControlWidthAfterLabel());
	}

	@Test
	void derivesNarrowLabelCustomizePlacementFromPropertiesPanel() {
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(20, 500, 8, 22, false, false, false);

		assertEquals(34, metrics.labelCustomizeX());
		assertEquals(217, metrics.labelCustomizeWidth());
		assertEquals(254, metrics.labelCustomizeY(100, 140, 300, 22));
		assertEquals(124, metrics.labelCustomizeY(100, 140, 120, 22));
	}

	@Test
	void derivesWideLabelCustomizePlacementFromPresetDropdown() {
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(20, 500, 8, 22, true, false, false);

		assertEquals(289, metrics.labelCustomizeX());
		assertEquals(217, metrics.labelCustomizeWidth());
		assertEquals(140, metrics.labelCustomizeY(100, 140, 300, 22));
	}

	@Test
	void clampsSmallAndNegativeInputsLikeScreenLayoutDid() {
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(5, 80, -3, 6, true, true, false);

		assertEquals(120, metrics.labelW);
		assertEquals(120, metrics.blockW);
		assertEquals(0, metrics.gap);
		assertEquals(6, metrics.rowGap);
		assertEquals(18, metrics.blockPreviewW);
		assertEquals(48, metrics.commonDropdownW);
		assertTrue(metrics.wideEditor);
		assertTrue(metrics.commonBulkEditor);
		assertTrue(metrics.folderLikeColorEditor);
	}

	@Test
	void narrowColumnsKeepPairedControlsInsideLabelCard() {
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(20, 390, 4, 22, false, false, false);

		assertEquals(190, metrics.labelW);
		assertEquals(190, metrics.blockW);
		assertTrue(metrics.dropdownButtonX(0) + metrics.labelActionButtonW <= metrics.labelX + metrics.labelW);
		assertTrue(metrics.dropdownButtonX(metrics.blockPreviewW + metrics.rowGap) + metrics.blockBrowseButtonW <= metrics.labelX + metrics.labelW);
	}
}
