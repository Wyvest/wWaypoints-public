package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

final class SettingsComposerLayerColorTest {
    @Test
    void hiddenLayersStayDimEvenWhenSelected() {
        assertEquals(0xFF666666, SettingsComposerLayerListRenderer.layerColor(false, false));
        assertEquals(0xFF666666, SettingsComposerLayerListRenderer.layerColor(false, true));
        assertEquals(0xFFFFFFFF, SettingsComposerLayerListRenderer.layerColor(true, true));
        assertEquals(0xFFE0E0E0, SettingsComposerLayerListRenderer.layerColor(true, false));
    }
}
