package com.wwaypoints.client;

import com.google.gson.JsonParser;
import com.wwaypoints.client.sharing.ReceivedLabelAppearance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ReceivedLabelAppearanceConfigTest {
    @Test
    void newAndLegacyConfigsPreserveSenderAppearanceByDefault() {
        assertEquals(ReceivedLabelAppearance.EXACT, new ModConfig().receivedLabelAppearance);
        assertPreference("{}", ReceivedLabelAppearance.EXACT);
    }

    @Test
    void unknownAndNullPreferencesFallBackToExactDuringImport() {
        assertPreference("{\"receivedLabelAppearance\":null}", ReceivedLabelAppearance.EXACT);
        assertPreference("{\"receivedLabelAppearance\":\"FUTURE_OPTION\"}", ReceivedLabelAppearance.EXACT);
        assertPreference("{\"config\":{\"receivedLabelAppearance\":null}}", ReceivedLabelAppearance.EXACT);
    }

    @Test
    void sanitizeRepairsNullPreferenceWithoutChangingValidChoice() {
        ModConfig config = new ModConfig();
        config.receivedLabelAppearance = null;
        ConfigStorage.sanitizeNewFields(config);
        assertEquals(ReceivedLabelAppearance.EXACT, config.receivedLabelAppearance);
        config.receivedLabelAppearance = ReceivedLabelAppearance.BEST_FIT;
        ConfigStorage.sanitizeNewFields(config);
        assertEquals(ReceivedLabelAppearance.BEST_FIT, config.receivedLabelAppearance);
    }

    @Test
    void choicesRoundTripWithStableSerializedNames() {
        for (ReceivedLabelAppearance preference : ReceivedLabelAppearance.values()) {
            ModConfig config = new ModConfig();
            config.receivedLabelAppearance = preference;
            String json = ConfigStorage.toJson(config);
            assertEquals(preference.name(), JsonParser.parseString(json).getAsJsonObject()
                .get("receivedLabelAppearance").getAsString());
            assertPreference(json, preference);
        }
        assertPreference("{\"config\":{\"receivedLabelAppearance\":\"BEST_FIT\"}}", ReceivedLabelAppearance.BEST_FIT);
    }

    private static void assertPreference(String json, ReceivedLabelAppearance preference) {
        ModConfig config = ConfigStorage.fromJson(json);
        assertNotNull(config);
        assertEquals(preference, config.receivedLabelAppearance);
    }
}
