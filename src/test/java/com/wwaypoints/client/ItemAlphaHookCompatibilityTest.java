package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

final class ItemAlphaHookCompatibilityTest {
    @Test
    void itemAlphaInjectionMatchesTheNativeAtlasBlitConstructor() throws Exception {
        ClassNode hook = read("com/wwaypoints/client/mixin/GuiRendererItemAlphaMixin");
        assumeTrue(hook != null, "Direct item rendering predates the GUI item atlas");
        ClassNode renderer = read("net/minecraft/client/gui/render/GuiRenderer");
        assertNotNull(renderer);
        boolean checked = false;
        for (var method : hook.methods) {
            if (method.visibleAnnotations == null) continue;
            for (var annotation : method.visibleAnnotations) {
                if (!annotation.desc.endsWith("/ModifyArgs;")) continue;
                String nativeName = ((List<String>) value(annotation, "method")).get(0);
                AnnotationNode at = injectionPoint(annotation);
                String target = (String) value(at, "target");
                boolean matched = false;
                for (var nativeMethod : renderer.methods) {
                    if (!nativeMethod.name.equals(nativeName)) continue;
                    for (var instruction : nativeMethod.instructions) {
                        if (instruction instanceof MethodInsnNode call) {
                            matched |= target.equals("L" + call.owner + ";" + call.name + call.desc);
                        }
                    }
                }
                assertTrue(matched, "Item alpha hook misses native constructor: " + target);
                checked = true;
            }
        }
        assertTrue(checked);
    }

    @Test
    void opacityCaptureInterceptsTheVanillaScissoredItemSubmission() throws Exception {
        ClassNode hook = read("com/wwaypoints/client/mixin/GuiItemAlphaCaptureMixin");
        assumeTrue(hook != null);
        ClassNode graphics = read("net/minecraft/client/gui/GuiGraphicsExtractor");
        if (graphics == null) graphics = read("net/minecraft/client/gui/GuiGraphics");
        assertNotNull(graphics);
        boolean matched = false;
        for (var method : hook.methods) {
            if (method.visibleAnnotations == null) continue;
            for (var annotation : method.visibleAnnotations) {
                if (!annotation.desc.endsWith("/ModifyArg;")) continue;
                AnnotationNode at = injectionPoint(annotation);
                String target = (String) value(at, "target");
                String name = ((List<String>) value(annotation, "method")).get(0);
                assertTrue(name.contains("("), "Overloaded native item methods require an exact descriptor");
                for (var nativeMethod : graphics.methods) {
                    if (!(nativeMethod.name + nativeMethod.desc).equals(name)) continue;
                    for (var instruction : nativeMethod.instructions) {
                        if (instruction instanceof MethodInsnNode call) {
                            matched |= target.equals("L" + call.owner + ";" + call.name + call.desc);
                        }
                    }
                }
            }
        }
        assertTrue(matched, "Opacity capture must intercept the native item submission");
    }

    private static AnnotationNode injectionPoint(AnnotationNode annotation) {
        Object at = value(annotation, "at");
        // Newer Mixin annotations accept multiple injection points.
        return at instanceof List<?> points ? (AnnotationNode) points.get(0) : (AnnotationNode) at;
    }

    private static Object value(AnnotationNode annotation, String name) {
        return annotation.values.get(annotation.values.indexOf(name) + 1);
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
