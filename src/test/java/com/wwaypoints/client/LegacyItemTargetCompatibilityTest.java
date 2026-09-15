package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

final class LegacyItemTargetCompatibilityTest {
    @Test
    void itemCompositingHasNativeTargetAndShutdownHooks() throws Exception {
        ClassNode bridge = read("com/wwaypoints/client/mixin/LegacyItemRenderTargetMixin");
        assumeTrue(bridge != null, "Atlas-based versions do not redirect the main target");
        ClassNode minecraft = read("net/minecraft/client/Minecraft");
        assertNotNull(minecraft);
        assertTrue(minecraft.methods.stream().anyMatch(method -> method.name.equals("getMainRenderTarget")
            && method.desc.equals("()Lcom/mojang/blaze3d/pipeline/RenderTarget;")));
        assertTrue(minecraft.methods.stream().anyMatch(method -> method.name.equals("close") && method.desc.equals("()V")));
        ClassNode helper = read("com/wwaypoints/render/LegacyItemAlphaRenderer");
        assertNotNull(helper);
        boolean rendersNativeItem = false;
        boolean composites = false;
        for (var method : helper.methods) {
            if (!method.name.equals("render")) continue;
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call) {
                    rendersNativeItem |= call.name.equals("renderItem") && call.owner.endsWith("/GuiGraphics");
                    composites |= call.name.equals("draw") && call.owner.endsWith("/LegacyItemAlphaComposite");
                }
            }
        }
        assertTrue(rendersNativeItem && composites, "Legacy opacity must composite the finished native item");
    }

    private ClassNode read(String name) throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(name + ".class")) {
            if (input == null) return null;
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(input).accept(node, 0);
            return node;
        }
    }
}
