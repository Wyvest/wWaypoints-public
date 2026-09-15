//? if (neoforge || forge) && >=1.21.9 && <26 {
/*package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class PackMetadataCompatibilityTest {
    @Test
    void splitResourceAndDataFormatsUseLoaderCompatibleMetadata() throws Exception {
        JsonObject pack = findWaypointPackMetadata();
        assertEquals("wWaypoints resources", pack.get("description").getAsString());

        boolean neoForge = getClass().getClassLoader().getResource(
                "net/neoforged/neoforge/resource/ResourcePackLoader.class") != null;
        if (neoForge) {
            assertEquals(1, pack.size(), "NeoForge's optional codec should receive no numeric format fields");
            return;
        }

        int dataFormat = pack.get("pack_format").getAsInt();
        assertTrue(dataFormat > 81, "Forge must use a post-transition data format accepted by both codecs");
        assertEquals(dataFormat, pack.get("min_format").getAsInt());
        assertEquals(dataFormat, pack.get("max_format").getAsInt());
        assertFalse(pack.has("supported_formats"));
    }

    private JsonObject findWaypointPackMetadata() throws Exception {
        var resources = getClass().getClassLoader().getResources("pack.mcmeta");
        while (resources.hasMoreElements()) {
            try (var reader = new InputStreamReader(resources.nextElement().openStream(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject pack = root.getAsJsonObject("pack");
                var description = pack == null ? null : pack.get("description");
                if (description != null && description.isJsonPrimitive()
                        && description.getAsJsonPrimitive().isString()
                        && "wWaypoints resources".equals(description.getAsString())) {
                    return pack;
                }
            }
        }
        fail("Processed wWaypoints pack.mcmeta was not found");
        throw new AssertionError();
    }
}
*///?}
