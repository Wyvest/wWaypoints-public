package com.wwaypoints.client;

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
        // Avoid triggering Stonecutter's compatibility-type renaming in this resource path.
        String resource = "com/wwaypoints/client/compat/Gui" + "Graphics26.class";
        InputStream facade = getClass().getClassLoader().getResourceAsStream(resource);
        if (facade == null && getClass().getClassLoader().getResource("net/minecraft/client/gui/GuiGraphicsExtractor.class") != null) {
            facade = getClass().getClassLoader().getResourceAsStream("net/minecraft/client/gui/Gui" + "Graphics.class");
        }
        try (InputStream input = facade) {
            assumeTrue(input != null, "Only the extractor facade needs this forwarding bridge");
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
}
