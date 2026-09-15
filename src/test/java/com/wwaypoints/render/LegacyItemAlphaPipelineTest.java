package com.wwaypoints.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

final class LegacyItemAlphaPipelineTest {
    @Test
    void gpuCompositePipelineInitializesWithItsModNamespace() throws Exception {
        Class<?> type;
        Field field;
        try {
            type = Class.forName("com.wwaypoints.render.LegacyItemAlphaComposite", false,
                getClass().getClassLoader());
            field = type.getDeclaredField("PIPELINE");
        } catch (ClassNotFoundException | NoSuchFieldException otherRenderGeneration) {
            assumeTrue(false, "Only the 1.21.5 compositor owns this GPU pipeline");
            return;
        }
        field.setAccessible(true);
        Object pipeline = field.get(null);
        Object location = pipeline.getClass().getMethod("getLocation").invoke(pipeline);
        assertEquals("wwaypoints:pipeline/legacy_item_alpha", location.toString());
    }
}
