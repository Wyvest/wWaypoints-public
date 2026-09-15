package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PlayerFaceRegionCompatibilityTest {
    //? if >=26.1 {
    /*@Test
    void resizedFacesKeepEightPixelSkinRegions() throws Exception {
        String path = "net/minecraft/client/gui/components/Player" + "FaceRenderer.class";
        //? if neoforge || forge
        path = "com/wwaypoints/client/compat/Player" + "FaceRenderer26.class";
        try (var input = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(input);
            var owner = new org.objectweb.asm.tree.ClassNode();
            new org.objectweb.asm.ClassReader(input).accept(owner, 0);
            int draws = 0;
            for (var method : owner.methods) {
                int regionDimensions = 0;
                for (var instruction : method.instructions) {
                    if (instruction instanceof org.objectweb.asm.tree.IntInsnNode constant && constant.operand == 8) regionDimensions++;
                    if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode call && call.name.equals("blit")) {
                        assertEquals(13, org.objectweb.asm.Type.getArgumentTypes(call.desc).length);
                        assertEquals(2, regionDimensions, "Each face/hat draw must explicitly sample 8 by 8 pixels");
                        regionDimensions = 0;
                        draws++;
                    }
                }
            }
            assertEquals(2, draws);
        }
    }
    *///?}
}
