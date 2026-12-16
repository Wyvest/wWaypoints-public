package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

final class GuiTextureRegionCompatibilityTest {
    @Test
    void scaledTextureFacadePreservesSourceRegionArguments() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        assumeTrue(loader.getResource("net/minecraft/client/gui/GuiGraphicsExtractor.class") != null);
        try (InputStream input = loader.getResourceAsStream("com/wwaypoints/client/compat/GuiGraphics26.class")) {
            assertNotNull(input);
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(input).accept(node, 0);
            boolean checked = false;
            for (var method : node.methods) {
                if (!method.name.equals("blit") || Type.getArgumentTypes(method.desc).length != 13) continue;
                boolean forwardsSource = false;
                for (var instruction : method.instructions) {
                    if (instruction instanceof MethodInsnNode call && call.name.equals("blit")) {
                        forwardsSource |= Type.getArgumentTypes(call.desc).length == 13;
                    }
                }
                assertTrue(forwardsSource, "Scaled blit must retain source width and height");
                checked = true;
            }
            assertTrue(checked, "Expected the tinted source-region overload");
        }
    }

    @Test
    void extractorAdaptersStayOutOfMinecraftNamespace() {
        ClassLoader loader = getClass().getClassLoader();
        assumeTrue(loader.getResource("net/minecraft/client/gui/GuiGraphicsExtractor.class") != null);
        assertNotNull(loader.getResource("com/wwaypoints/client/compat/GuiGraphics26.class"));
        assertNotNull(loader.getResource("com/wwaypoints/client/compat/PlayerFaceRenderer26.class"));
        assertNull(loader.getResource("net/minecraft/client/gui/GuiGraphics.class"));
        assertNull(loader.getResource("net/minecraft/client/gui/components/PlayerFace" + "Renderer.class"));
    }
}
