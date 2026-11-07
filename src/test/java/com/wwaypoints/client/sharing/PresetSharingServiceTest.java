package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import com.google.gson.*;
import com.wwaypoints.client.label.preset.SharedPresetSnapshot;
import static org.junit.jupiter.api.Assertions.*;

class PresetSharingServiceTest {
    @Test void acceptsBackendOpaqueHexIdentitiesWithoutRequiringDashedUuid() {
        assertDoesNotThrow(() -> PresetSharingService.validateDeliveryId("00112233445566778899aabbccddeeff"));
        assertThrows(IllegalArgumentException.class, () -> PresetSharingService.validateDeliveryId("../other/accept"));
        assertThrows(IllegalArgumentException.class, () -> PresetSharingService.validateDeliveryId(""));
    }
    @Test void unsupportedRequestDoesNotHideValidNeighborOrLoseDeclineIdentity() {
        JsonObject inbox = JsonParser.parseString("{\"requests\":[{\"id\":\"00112233445566778899aabbccddeeff\",\"sender_username\":\"Sender\",\"preset_name\":\"Bad\",\"payload\":{}},{\"id\":\"112233445566778899aabbccddeeff00\",\"sender_username\":\"Sender\",\"preset_name\":\"Good\",\"payload\":{\"name\":\"Good\",\"formatVersion\":1,\"composition\":{\"schemaVersion\":1}}}]}").getAsJsonObject();
        var requests = PresetSharingService.parseInbox(inbox);
        assertEquals(2, requests.size());
        assertEquals("00112233445566778899aabbccddeeff", requests.get(0).id());
        assertThrows(IllegalArgumentException.class, () -> SharedPresetSnapshot.preview(requests.get(0).payload()));
        assertDoesNotThrow(() -> SharedPresetSnapshot.preview(requests.get(1).payload()));
    }

}
