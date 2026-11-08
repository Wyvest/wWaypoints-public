package com.wwaypoints.client;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ExtraFeaturesTest {
    @Test void newUsersAndExplicitOptOutStayOffAcrossSettingsRoundTrips() {
        ModConfig config = ConfigStorage.createDefaultConfig();
        assertFalse(ExtraFeatures.enabled(config));
        config.nickHider = true;
        config.signGuiPopup = false;
        assertFalse(ExtraFeatures.enabled(ConfigStorage.fromJson(ConfigStorage.toSettingsJson(config))));
        config.extrasEnabled = true;
        assertTrue(ExtraFeatures.enabled(ConfigStorage.fromJson(ConfigStorage.toSettingsJson(config))));
        assertFalse(ExtraFeatures.enabled(ConfigStorage.fromJson("{}")));
    }

    @Test void activeLegacyExtrasAreAdoptedWithoutChangingIndividualPreferences() {
        for (String json : java.util.List.of("{\"signGuiPopup\":false}", "{\"nickHider\":true}",
            "{\"sneakKeybindOverrides\":true}", "{\"toggleSneakIndicatorMode\":\"ALWAYS\"}",
            "{\"crawlToggleSneakIndicator\":true}", "{\"showHiddenPotionEffectsOnHud\":true}",
            "{\"toggleSneakBetterInteractions\":false}")) {
            assertTrue(ExtraFeatures.enabled(ConfigStorage.fromJson(json)), json);
        }
        ModConfig sign = ConfigStorage.fromJson("{\"signGuiPopup\":false}");
        assertFalse(sign.signGuiPopup);
        sign.extrasEnabled = false;
        assertFalse(ServerFeaturePolicy.suppressesSignEditor(sign));
        assertFalse(sign.signGuiPopup);
    }

    @Test void defaultAdvancedOptionsAwaitExistingBindingsRatherThanOptingEveryoneIn() {
        ModConfig config = new ModConfig();
        config.toggleSneakStaySneakedInContainers = true;
        config.toggleSneakBetterInteractions = true;
        assertTrue(ExtraFeatures.migrate(JsonParser.parseString("{}").getAsJsonObject(), config));
        assertNull(config.extrasEnabled);
        assertFalse(ConfigStorage.toJson(config).contains("extrasEnabled"));
        assertTrue(ExtraFeatures.resolveLegacyBindings(config, false, false, false));
        assertFalse(ExtraFeatures.enabled(config));
        assertFalse(ExtraFeatures.resolveLegacyBindings(config, true, true, true));
        assertFalse(ExtraFeatures.enabled(config));
        for (int binding = 0; binding < 3; binding++) {
            config.extrasEnabled = null;
            assertTrue(ExtraFeatures.resolveLegacyBindings(config, binding == 0, binding == 1, binding == 2));
            assertTrue(ExtraFeatures.enabled(config));
        }
    }

    @Test void explicitOptOutWinsOverOldBindingsAndSettings() {
        ModConfig config = ConfigStorage.fromJson("{\"extrasEnabled\":false,\"nickHider\":true,\"signGuiPopup\":false}");
        assertFalse(ExtraFeatures.enabled(config));
        assertFalse(ExtraFeatures.resolveLegacyBindings(config, true, true, true));
        assertFalse(ExtraFeatures.migrate(JsonParser.parseString("{\"extrasEnabled\":false}").getAsJsonObject(), config));
        assertTrue(config.nickHider);
        assertFalse(config.signGuiPopup);
    }
}
