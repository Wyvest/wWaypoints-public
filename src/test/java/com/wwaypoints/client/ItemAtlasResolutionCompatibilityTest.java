package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.IntInsnNode;

/**
 * The GUI item atlas allocates one slot of {@code 16 * guiScale} texels per item model and
 * blits it back over exactly {@code 16 * guiScale} physical pixels, so a slot is pixel-for-pixel
 * with its output. Raising that base size renders every item in the game at a higher resolution
 * and then point-samples it back down through the atlas' nearest-filtered blit, which destroys
 * thin high-frequency detail. The scrolling enchantment glint is the visible casualty: it breaks
 * up and flickers on every glinted item, not only on waypoint icons.
 */
final class ItemAtlasResolutionCompatibilityTest {
    @Test
    void waypointsDoesNotOverrideTheSharedItemAtlasResolution() {
        assertNull(
            getClass().getClassLoader().getResource("com/wwaypoints/client/mixin/GuiRendererItemAtlasSizeMixin.class"),
            "wWaypoints must not resize the shared GUI item atlas; it is global and breaks enchantment glint"
        );
    }

    @Test
    void nativeAtlasPreparationStillHasOneBaseResolutionConstant() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        try (InputStream input = loader.getResourceAsStream("net/minecraft/client/gui/render/GuiRenderer.class")) {
            assumeTrue(input != null);
            ClassNode renderer = new ClassNode(Opcodes.ASM9);
            new ClassReader(input).accept(renderer, 0);
            int count = 0;
            for (var method : renderer.methods) {
                if (!method.name.equals("prepareItemElements") || !method.desc.equals("()V")) continue;
                for (var instruction : method.instructions) {
                    if (instruction instanceof IntInsnNode value && value.operand == 16) count++;
                }
            }
            assertNotNull(renderer.name);
            assertEquals(1, count, "The native atlas base size is still a single constant");
        }
    }
}
