package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsComposerCanvasModelTest {
	@Test
	void aHiddenHeightGuideCannotBeGrabbed() {
		assertFalse(SettingsComposerCanvasModel.hitLabelHeightGuide(false, true, 100.0F, 100.0, 1.0F));
	}

	@Test
	void aVisibleHeightGuideIsGrabbedOnlyNearItsLine() {
		assertTrue(SettingsComposerCanvasModel.hitLabelHeightGuide(true, true, 100.0F, 100.0, 1.0F));
		assertTrue(SettingsComposerCanvasModel.hitLabelHeightGuide(true, true, 100.0F, 105.0, 1.0F));
		assertFalse(SettingsComposerCanvasModel.hitLabelHeightGuide(true, true, 100.0F, 106.0, 1.0F));
		assertFalse(SettingsComposerCanvasModel.hitLabelHeightGuide(true, false, 100.0F, 100.0, 1.0F));
	}
}
