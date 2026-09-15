package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Checks the processed hook against native bytecode without initializing Minecraft or Mixin. */
final class PostCompositeHookCompatibilityTest {
	@Test
	void postCompositeHookInterceptsNativeDepthClearWithCompatibleArguments() throws Exception {
		ClassNode hook = read("com/wwaypoints/client/mixin/GameRendererPostCompositeFillMixin");
		assumeTrue(hook != null, "Post-composite rendering is supported from Minecraft 1.21.6");
		AnnotationNode mixin = hook.invisibleAnnotations.stream()
			.filter(annotation -> annotation.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;"))
			.findFirst().orElseThrow();
		Type owner = (Type) ((List<?>) value(mixin, "value")).get(0);
		ClassNode nativeClass = read(owner.getInternalName());
		assertNotNull(nativeClass, "The processed mixin owner must exist in Minecraft");
		boolean checked = false;
		for (var handler : hook.methods) {
			if (handler.visibleAnnotations == null) continue;
			for (var injection : handler.visibleAnnotations) {
				if (!injection.desc.equals("Lorg/spongepowered/asm/mixin/injection/Inject;")) continue;
				String selector = (String) ((List<?>) value(injection, "method")).get(0);
				Object points = value(injection, "at");
				AnnotationNode point = (AnnotationNode) (points instanceof List<?> list ? list.get(0) : points);
				String target = (String) value(point, "target");
				assertTrue(target.contains(";clearDepthTexture("), "Fill must run before world depth is cleared");
				boolean matched = false;
				for (var method : nativeClass.methods) {
					if (!selector.equals(method.name) && !selector.equals(method.name + method.desc)) continue;
					for (var instruction : method.instructions) {
						if (!(instruction instanceof MethodInsnNode call)
							|| !target.equals("L" + call.owner + ";" + call.name + call.desc)) continue;
						Type[] arguments = Type.getArgumentTypes(handler.desc);
						assertTrue(arguments.length > 0);
						assertEquals("org/spongepowered/asm/mixin/injection/callback/CallbackInfo",
							arguments[arguments.length - 1].getInternalName());
						// Mixin accepts callback-only handlers or the complete native argument list.
						assertTrue(arguments.length == 1 || Arrays.equals(Type.getArgumentTypes(method.desc),
							Arrays.copyOf(arguments, arguments.length - 1)),
							"Handler arguments do not match " + method.name + method.desc);
						matched = true;
					}
				}
				assertTrue(matched, "Post-composite hook misses native " + owner.getInternalName()
					+ "." + selector + " invocation " + target);
				checked = true;
			}
		}
		assertTrue(checked, "The compiled post-composite mixin must declare an injection");
	}

	private static Object value(AnnotationNode annotation, String name) {
		return annotation.values.get(annotation.values.indexOf(name) + 1);
	}

	private ClassNode read(String name) throws Exception {
		try (InputStream input = getClass().getClassLoader().getResourceAsStream(name + ".class")) {
			if (input == null) return null;
			ClassNode node = new ClassNode(Opcodes.ASM9);
			new ClassReader(input).accept(node, ClassReader.SKIP_DEBUG);
			return node;
		}
	}
}
