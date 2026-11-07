package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsControlWidthTest {
    @Test
    void compactControlsKeepTheirRightEdgeAndLeaveRoomForDescriptions() {
        for (int panelWidth : new int[]{280, 360, 480, 680, 1000}) {
            int width = SettingsContentLayout.controlWidthForRows(panelWidth);
            assertTrue(width >= 112 && width <= 160);
            var row = SettingsContentLayout.rowLayout(false, 0, panelWidth, panelWidth, width, true);
            assertTrue(row.controlX() + row.controlW() <= panelWidth - row.pad());
            if (!row.stackControl()) {
                assertEquals(panelWidth - row.pad(), row.controlX() + row.controlW());
                assertTrue(row.innerX() + row.labelW() + row.gap() <= row.controlX());
            }
        }
    }

    @Test
    void actionButtonsFitShortAndLongLabelsWithoutStretchingToTheControlColumn() {
        assertEquals(60, SettingsContentLayout.actionButtonWidth(30));
        assertEquals(60, SettingsContentLayout.actionButtonWidth(36));
        assertEquals(114, SettingsContentLayout.actionButtonWidth(90));
        assertEquals(204, SettingsContentLayout.actionButtonWidth(180));
    }
}
