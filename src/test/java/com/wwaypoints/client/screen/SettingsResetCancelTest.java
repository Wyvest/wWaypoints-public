package com.wwaypoints.client.screen;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsResetCancelTest {
    @Test
    void cancelClosesTheHoldPopupWithoutResettingOrReopeningSettings() throws Exception {
        var popup = new SettingsFactoryResetPopup();
        popup.openSettings();
        assertTrue(popup.isOpen());
        popup.close();
        assertFalse(popup.isOpen());

        String source = Files.readString(Path.of(
            "src/client/java/com/wwaypoints/client/screen/SettingsFactoryResetPopup.java"));
        String close = source.substring(source.indexOf("void close()"), source.indexOf("boolean keyPressed("));
        assertTrue(close.contains("hold.cancel()"));
        assertFalse(close.contains("resetConfigToDefaults"));
        assertFalse(close.contains("setScreen"));
        assertFalse(close.contains("init()"));
    }
}
