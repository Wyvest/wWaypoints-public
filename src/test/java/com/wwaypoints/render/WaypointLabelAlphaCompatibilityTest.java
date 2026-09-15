package com.wwaypoints.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.Test;

final class WaypointLabelAlphaCompatibilityTest {
    @Test
    void nativeTextShaderRejectsTheseFaintColorsBeforeBlending() throws Exception {
        // 26.2 consolidated GUI/world text shaders under core/text; the cutoff remains the same.
        //? if >=26.2 {
        /*String shaderPath = "assets/minecraft/shaders/core/text.fsh";
        *///?} else {
        String shaderPath = "assets/minecraft/shaders/core/rendertype_text.fsh";
        //?}
        try (var input = nativeShader(shaderPath)) {
            assertNotNull(input, "Native text shader must remain inspectable for fade compatibility");
            String shader = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(shader.contains("color.a < 0.1"), "Revisit the compatibility threshold if vanilla changes its text cutoff");
        }
    }

    private java.io.InputStream nativeShader(String path) {
        var input = getClass().getClassLoader().getResourceAsStream(path);
        // NeoForge's transforming test layer excludes the resource-only client-extra
        // module. Its native assets remain available to the parent JVM loader.
        return input != null ? input : ClassLoader.getSystemResourceAsStream(path);
    }

    @Test
    void explicitInvisibleTextNeverBecomesOpaqueAtTheEndOfAFade() {
        assertFalse(WaypointLabelGraphics.visibleTextColor(0x00FFFFFF));
        //? if <1.21.6 {
        /*assertFalse(WaypointLabelGraphics.visibleTextColor(0x01FFFFFF));
        assertFalse(WaypointLabelGraphics.visibleTextColor(0x03FFFFFF));
        *///?} else {
        assertTrue(WaypointLabelGraphics.visibleTextColor(0x01FFFFFF));
        //?}
        assertTrue(WaypointLabelGraphics.visibleTextColor(0x04FFFFFF));
        assertTrue(WaypointLabelGraphics.visibleTextColor(0x80FFFFFF));
        assertTrue(WaypointLabelGraphics.visibleTextColor(0xFFFFFFFF));
    }
}
