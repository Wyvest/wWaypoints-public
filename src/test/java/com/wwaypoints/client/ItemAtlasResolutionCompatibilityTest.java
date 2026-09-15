package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.IntInsnNode;

final class ItemAtlasResolutionCompatibilityTest {
    @Test
    void nativeAtlasPreparationStillHasOneBaseResolutionConstant() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        assumeTrue(loader.getResource("com/wwaypoints/client/mixin/GuiRendererItemAtlasSizeMixin.class") != null);
        try (InputStream input = loader.getResourceAsStream("net/minecraft/client/gui/render/GuiRenderer.class")) {
            assertNotNull(input);
            ClassNode renderer = new ClassNode(Opcodes.ASM9);
            new ClassReader(input).accept(renderer, 0);
            int count = 0;
            for (var method : renderer.methods) {
                if (!method.name.equals("prepareItemElements") || !method.desc.equals("()V")) continue;
                for (var instruction : method.instructions) {
                    if (instruction instanceof IntInsnNode value && value.operand == 16) count++;
                }
            }
            assertEquals(1, count, "The atlas resolution hook must target precisely one native base size");
        }
    }
}
