package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

final class LegacyTextureBlendContractTest {
    @Test
    void rawTextureBlitEnablesBlendingAfterFlushingEarlierGuiBatches() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(
            "com/wwaypoints/client/compat/LegacyGuiTextureBlit.class")) {
            assumeTrue(input != null);
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(input).accept(node, 0);
            boolean flushed = false, blending = false, configured = false, checked = false;
            for (var method : node.methods) {
                if (!method.name.equals("draw")) continue;
                for (var instruction : method.instructions) {
                    if (!(instruction instanceof MethodInsnNode call)) continue;
                    if (call.name.equals("flush")) flushed = true;
                    if (call.name.equals("enableBlend")) { assertTrue(flushed); blending = true; }
                    if (call.name.equals("defaultBlendFunc")) configured = true;
                    if (call.name.equals("blit")) { assertTrue(blending && configured); checked = true; }
                }
            }
            assertTrue(checked);
        }
    }
}
