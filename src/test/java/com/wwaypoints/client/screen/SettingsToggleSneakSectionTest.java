package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

final class SettingsToggleSneakSectionTest {
    @Test
    void disclosureOwnsItsFocusStylingWithoutTheSharedOuterOutline() {
        var disclosure = new SettingsAdvancedDisclosure(0, 0, 200, 16, new SettingsToggleSneakDisclosure());
        assertFalse(SettingsScreenChromeRenderer.drawsSharedFocusOutline(disclosure));
    }

    @Test
    void disclosureRetainsItsOwnRowWhenCollapsedAndRevealsContentGradually() {
        assertEquals(100, SettingsToggleSneakDisclosure.revealBottom(100, 300, 0));
        assertEquals(150, SettingsToggleSneakDisclosure.revealBottom(100, 300, 0.25F));
        assertEquals(200, SettingsToggleSneakDisclosure.revealBottom(100, 300, 0.5F));
        assertEquals(300, SettingsToggleSneakDisclosure.revealBottom(100, 300, 1));
    }

    @Test
    void disclosureBoundsStayWithinTheMeasuredContent() {
        assertEquals(100, SettingsToggleSneakDisclosure.revealBottom(100, 300, -1));
        assertEquals(300, SettingsToggleSneakDisclosure.revealBottom(100, 300, 2));
        assertEquals(100, SettingsToggleSneakDisclosure.revealBottom(100, 80, 1));
    }

    @Test
    void searchRevealsOnlyAdvancedToggleSneakRows() {
        for (String label : java.util.List.of("Stay Sneaked in Containers", "Better Sneak Interactions",
            "Sneak Keybind Overrides", "Toggle Sneak Indicator")) {
            assertTrue(SettingsToggleSneakSection.isAdvancedResult("Toggle Sneak", label));
            assertFalse(SettingsToggleSneakSection.isAdvancedResult("Gameplay utilities", label));
        }
        for (String label : java.util.List.of("Hold Sneak Keybind", "Toggle Sneak Keybind")) {
            assertFalse(SettingsToggleSneakSection.isAdvancedResult("Toggle Sneak", label));
        }
        assertFalse(SettingsToggleSneakSection.isAdvancedResult("Toggle Sneak", null));
    }
}
