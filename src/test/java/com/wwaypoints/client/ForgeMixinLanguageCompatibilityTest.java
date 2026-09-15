//? if forge && (=1.20.6 || >=26.1) {
/*package com.wwaypoints.client;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.MixinEnvironment.CompatibilityLevel;
import org.spongepowered.asm.util.LanguageFeatures;
import static org.junit.jupiter.api.Assertions.*;

final class ForgeMixinLanguageCompatibilityTest {
    @Test
    void configuredNativeMixinLevelSupportsEveryCompiledMixin() throws Exception {
        var loader = getClass().getClassLoader();
        try (var input = loader.getResourceAsStream("wwaypoints.client.mixins.json")) {
            assertNotNull(input);
            var config = JsonParser.parseReader(new InputStreamReader(input)).getAsJsonObject();
            //? if >=26.2 {
            assertTrue(config.getAsJsonArray("client").contains(
                new com.google.gson.JsonPrimitive("ForgeLevelRendererSubmitMixin")),
                "Forge 26.2 requires the packaged world-submission bridge");
            //?}
            var level = CompatibilityLevel.valueOf(config.get("compatibilityLevel").getAsString());
            //? if =1.20.6 {
            assertEquals(CompatibilityLevel.JAVA_17, level);
            //?} else {
            assertEquals(CompatibilityLevel.JAVA_21, level);
            //?}
            String prefix = config.get("package").getAsString().replace('.', '/') + "/";
            for (var entry : config.getAsJsonArray("client")) {
                String name = prefix + entry.getAsString();
                try (var bytes = loader.getResourceAsStream(name + ".class")) {
                    assertNotNull(bytes, name);
                    var node = new ClassNode(Opcodes.ASM9);
                    new ClassReader(bytes).accept(node, 0);
                    assertTrue(level.supports(LanguageFeatures.scan(node)), name);
                    if (entry.getAsString().equals("GuiWaypointOverlayMixin")) {
                        assertOverlayHooksEveryNativeReturn(node);
                    }
                }
            }
        }
    }

    private static void assertOverlayHooksEveryNativeReturn(ClassNode mixin) {
        var method = mixin.methods.stream()
            .filter(candidate -> candidate.name.equals("wwaypoints$extractWaypointOverlay"))
            .findFirst().orElseThrow();
        var inject = method.visibleAnnotations.stream()
            .filter(annotation -> annotation.desc.endsWith("/Inject;"))
            .findFirst().orElseThrow();
        var ats = (java.util.List<?>) inject.values.get(inject.values.indexOf("at") + 1);
        assertEquals(1, ats.size());
        var at = (org.objectweb.asm.tree.AnnotationNode) ats.get(0);
        assertEquals("RETURN", at.values.get(at.values.indexOf("value") + 1),
            "ForgeLayeredDraw returns before the vanilla tail; labels must run on that return");
    }
}
*///?}
