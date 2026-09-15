package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class LegacyVertexFinalizationContractTest {
    @Test
    void adaptersFinalizeVerticesOnlyWhenTheMinecraftApiRequiresIt() {
        AtomicInteger finalizations = new AtomicInteger();
        VertexConsumer[] proxyRef = new VertexConsumer[1];
        proxyRef[0] = (VertexConsumer) Proxy.newProxyInstance(
            VertexConsumer.class.getClassLoader(),
            new Class<?>[] {VertexConsumer.class},
            (proxy, method, args) -> {
                if (method.getName().equals("endVertex")) {
                    finalizations.incrementAndGet();
                }
                if (method.getReturnType().isInstance(proxyRef[0])) {
                    return proxyRef[0];
                }
                if (!method.getReturnType().isPrimitive()) {
                    return null;
                }
                return primitiveDefault(method.getReturnType());
            }
        );

        PoseStack.Pose pose = new PoseStack().last();
        CompatVertex.positionColor(proxyRef[0], pose, 1, 2, 3, 4, 5, 6, 7);
        CompatVertex.lineVertex(proxyRef[0], pose, 1, 2, 3, 4, 5, 6, 7, 0, 1, 0);

        //? if <1.21
        //assertEquals(2, finalizations.get());
        //? if >=1.21
        assertEquals(0, finalizations.get());
    }

    private static Object primitiveDefault(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == float.class) return 0.0f;
        if (type == double.class) return 0.0d;
        if (type == char.class) return '\0';
        return null;
    }
}
