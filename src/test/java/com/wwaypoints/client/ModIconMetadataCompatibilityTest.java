package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ModIconMetadataCompatibilityTest {
    //? if neoforge {
    /*@Test
    void packagedDescriptorUsesTheNativeIconPropertyAndExistingSquareAsset() throws Exception {
        String descriptor = null;
        for (String name : new String[] {"META-INF/neoforge.mods.toml", "META-INF/mods.toml"}) {
            var resources = getClass().getClassLoader().getResources(name);
            while (resources.hasMoreElements()) {
                try (var input = resources.nextElement().openStream()) {
                    String candidate = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                    if (candidate.contains("modId=\"wwaypoints\"")) descriptor = candidate;
                }
            }
        }
        assertNotNull(descriptor, "The processed wWaypoints descriptor must be present");
        assertFalse(descriptor.contains("${"), "All metadata placeholders must be expanded");
        String property = "logoFile";
        //? if >=26.2 {
        property = "iconFile";
        assertFalse(descriptor.contains("logoFile="), "NeoForge 26.2 deprecates the legacy logo property");
        //?}
        assertTrue(descriptor.contains(property + "=\"assets/wwaypoints/icon.png\""));
        try (var input = getClass().getClassLoader().getResourceAsStream("assets/wwaypoints/icon.png")) {
            assertNotNull(input);
            var icon = javax.imageio.ImageIO.read(input);
            assertNotNull(icon);
            assertEquals(icon.getWidth(), icon.getHeight(), "iconFile uses the existing square icon");
        }
    }
    *///?}
}
