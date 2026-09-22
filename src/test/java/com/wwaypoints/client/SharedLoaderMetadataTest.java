package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class SharedLoaderMetadataTest {
    //? if fabric {
    @Test
    void bothDescriptorsPreserveTheSameInitializerAndResourceContracts() throws Exception {
        JsonObject fabric = descriptor("fabric.mod.json");
        JsonObject quilt = descriptor("quilt.mod.json");
        JsonObject loader = quilt.getAsJsonObject("quilt_loader");
        assertEquals(fabric.get("id"), loader.get("id"));
        assertEquals(fabric.get("version"), loader.get("version"));
        assertEquals(fabric.get("entrypoints"), loader.get("entrypoints"));
        assertEquals("net.fabricmc:intermediary", loader.get("intermediate_mappings").getAsString());
        assertEquals(fabric.get("environment"), quilt.getAsJsonObject("minecraft").get("environment"));
        assertEquals(fabric.get("mixins"), quilt.get("mixin"));
        assertEquals(fabric.get("accessWidener"), quilt.get("access_widener"));
        assertEquals(fabric.getAsJsonObject("custom").get("modmenu"), quilt.get("modmenu"));
        var entrypoints = loader.getAsJsonObject("entrypoints");
        assertTrue(entrypoints.has("main") && entrypoints.has("client") && entrypoints.has("modmenu"));
        assertFalse(entrypoints.has("init") || entrypoints.has("client_init"));
    }

    private JsonObject descriptor(String name) throws Exception {
        var resources = getClass().getClassLoader().getResources(name);
        while (resources.hasMoreElements()) {
            try (var reader = new InputStreamReader(resources.nextElement().openStream(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject identity = root.has("quilt_loader") ? root.getAsJsonObject("quilt_loader") : root;
                if (identity.has("id") && "wwaypoints".equals(identity.get("id").getAsString())) return root;
            }
        }
        throw new AssertionError("Missing processed " + name);
    }
    //?}

    //? if quilt {
    /*@Test
    void nativeQuiltLoaderAcceptsTheGeneratedDescriptor(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws Exception {
        String json = descriptor("quilt.mod.json").toString();
        var path = java.nio.file.Files.writeString(directory.resolve("quilt.mod.json"), json);
        {
            var metadata = org.quiltmc.loader.impl.metadata.qmj.ModMetadataReader.read(path);
            assertEquals("wwaypoints", metadata.id());
            assertEquals("com.wwaypoints", metadata.group());
            assertEquals("net.fabricmc:intermediary", metadata.intermediateMappings());
            assertTrue(metadata.containsValue("modmenu"));
            assertEquals("assets/wwaypoints/icon.png", metadata.icon(128));
        }
    }
    *///?}
}
