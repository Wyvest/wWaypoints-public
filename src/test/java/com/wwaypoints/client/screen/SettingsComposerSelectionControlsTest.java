package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SettingsComposerSelectionControlsTest {
	@Test
	void multiSelectionScaleLabelUsesMultiplicationSign() {
		assertEquals("\u00D71.00", SettingsComposerSelectionControls.multiSelectionScaleLabel(1.0F).getString());
	}
}
