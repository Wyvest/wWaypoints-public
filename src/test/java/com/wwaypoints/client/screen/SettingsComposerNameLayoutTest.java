package com.wwaypoints.client.screen;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsComposerNameLayoutTest {
    @Test void nameRowKeepsLabelAndFieldOnSeparateFullWidthLines() {
        for (int panelWidth : new int[]{210, 230, 260}) {
            var field = new OffsetEditBox(null, 0, 0, 10, 20, Component.empty(), 0)
                .withUiChrome().withCompactChrome();
            int next = SettingsComposerPropsLayout.addControlRow(80, 20, 6, "Waypoint Name", null,
                field, 100, panelWidth, null, (y, label, description, x, w, h) -> {
                    assertEquals(panelWidth - 16, w);
                    assertEquals(80, y);
                }, widget -> {}, widget -> {});
            assertEquals(100, field.getY());
            assertEquals(panelWidth - 20, field.getWidth());
            assertTrue(field.getX() + field.getWidth() < 100 + panelWidth);
            assertEquals(126, next);
            assertFalse(SettingsScreenChromeRenderer.drawsSharedFocusOutline(field));
        }
    }
}
