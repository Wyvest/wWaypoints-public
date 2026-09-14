package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiScaleTest {
	@Test
	void legacyInBetweenPresetNormalizesToMedium() {
		assertEquals(UiScale.MENU_SCALE_MEDIUM, UiScale.normalizeMenuReferenceScale(2.5f));
		assertEquals("Medium", UiScale.menuReferenceScaleLabel(2.5f));
	}

	@Test
	void menuReferenceScaleSnapsLegacyValuesToSupportedPresets() {
		assertEquals(UiScale.MENU_SCALE_SMALL, UiScale.normalizeMenuReferenceScale(0.5f));
		assertEquals(UiScale.MENU_SCALE_MEDIUM, UiScale.normalizeMenuReferenceScale(2.1f));
		assertEquals(UiScale.MENU_SCALE_MEDIUM, UiScale.normalizeMenuReferenceScale(2.4f));
		assertEquals(UiScale.MENU_SCALE_LARGE, UiScale.normalizeMenuReferenceScale(3.8f));
	}

	@Test
	void mediumRemapsByResolution() {
		assertEquals(2.0f, UiScale.menuTargetGuiScaleForScreenHeight(1440, UiScale.MENU_SCALE_MEDIUM));
		assertEquals(2.5f, UiScale.menuTargetGuiScaleForScreenHeight(1080, UiScale.MENU_SCALE_MEDIUM));
		assertEquals(2.5f, UiScale.menuTargetGuiScaleForScreenHeight(720, UiScale.MENU_SCALE_MEDIUM));
	}

	@Test
	void largeIsActuallyLargeAt1440pWithoutGrowingAtLowerResolutions() {
		assertEquals(4.0f, UiScale.menuTargetGuiScaleForScreenHeight(1440, UiScale.MENU_SCALE_LARGE));
		assertEquals(3.0f, UiScale.menuTargetGuiScaleForScreenHeight(1080, UiScale.MENU_SCALE_LARGE));
		assertEquals(3.0f, UiScale.menuTargetGuiScaleForScreenHeight(720, UiScale.MENU_SCALE_LARGE));
	}

	@Test
	void lowResolutionSmallNeverShrinksBitmapFontBelowNativeScale() {
		assertEquals(1.0f, UiScale.menuTargetGuiScaleForScreenHeight(1080, UiScale.MENU_SCALE_SMALL));
		assertEquals(1.0f, UiScale.menuTargetGuiScaleForScreenHeight(900, UiScale.MENU_SCALE_SMALL));
		assertEquals(1.0f, UiScale.menuTargetGuiScaleForScreenHeight(768, UiScale.MENU_SCALE_SMALL));
		assertEquals(1.0f, UiScale.menuTargetGuiScaleForScreenHeight(720, UiScale.MENU_SCALE_SMALL));
	}
}
