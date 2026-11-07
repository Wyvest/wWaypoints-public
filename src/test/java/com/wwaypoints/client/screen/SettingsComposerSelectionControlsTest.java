package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SettingsComposerSelectionControlsTest {
	@Test
	void multiSelectionScaleLabelUsesMultiplicationSign() {
		assertEquals("\u00D71.00", SettingsComposerSelectionControls.multiSelectionScaleLabel(1.0F).getString());
	}

    @Test
    void nameResetUsesTemplatesInSpecialEditorsAndResolvedNamesForWaypoints() {
        for (var kind : HopliteAppearanceScreen.Kind.values()) {
            String template = SettingsSpecialAppearanceModel.defaultAppearance(kind).waypointName;
            assertEquals(template, SettingsComposerDetachedControls.defaultWaypointName(true, kind));
            assertEquals(SettingsSpecialAppearanceModel.previewName(kind, template),
                SettingsComposerDetachedControls.defaultWaypointName(false, kind));
        }
        org.junit.jupiter.api.Assertions.assertNull(SettingsComposerDetachedControls.defaultWaypointName(false, null));
    }
}
