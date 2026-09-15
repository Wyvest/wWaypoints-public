package com.wwaypoints.client;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WaypointOutlineThicknessCompatibilityTest {
	@Test
	void rendererRoutesResolvedThicknessIntoEveryLineRenderType() throws Exception {
		ClassNode renderer = read("com/wwaypoints/client/WaypointWorldRenderer");
		MethodNode selector = method(renderer, "lineRenderType");
		Type[] selectorArguments = Type.getArgumentTypes(selector.desc);
		assertEquals(3, selectorArguments.length);
		assertEquals(Type.FLOAT_TYPE, selectorArguments[2]);

		int widthAwareSelections = 0;
		for (var instruction : selector.instructions) {
			if (instruction instanceof MethodInsnNode call
				&& call.owner.equals("com/wwaypoints/client/WaypointBlockRenderTypes")
				&& Type.getArgumentTypes(call.desc).length == 1
				&& Type.getArgumentTypes(call.desc)[0].equals(Type.FLOAT_TYPE)) {
				widthAwareSelections++;
			}
		}
		assertEquals(3, widthAwareSelections, "depth, transparent-host, and x-ray lines must receive their resolved width");
	}

	@Test
	void legacyLineRenderStateReceivesConfiguredWidth() throws Exception {
		//? if <1.21.11 {
		/*ClassNode renderTypes = read("com/wwaypoints/client/WaypointBlockRenderTypes");
		MethodNode xray = method(renderTypes, "xrayLines");
		assertTrue(invokes(xray, "java/lang/Float", "floatToIntBits", "(F)I"),
			"the width must participate in the render-type cache key");

		//? if >=1.21.5 {
		MethodNode factory = method(renderTypes, "createLines", "(Ljava/lang/String;Lcom/mojang/blaze3d/platform/DepthTestFunction;F)");
		//?} else {
		//MethodNode factory = method(read("com/wwaypoints/client/LegacyRenderTypes"), "lines", "(Ljava/lang/String;ZF)");
		//?}
		assertTrue(invokes(factory, "java/util/OptionalDouble", "of", "(D)Ljava/util/OptionalDouble;"));
		//? if >=1.21.5
		MethodNode stateFactory = method(read("com/wwaypoints/client/RenderPipelineStateFactory"), "create");
		//? if <1.21.5
		//MethodNode stateFactory = factory;
		assertTrue(invokes(stateFactory, "net/minecraft/client/renderer/RenderStateShard$LineStateShard", "<init>",
			"(Ljava/util/OptionalDouble;)V"));
		*///?} else {
		assertTrue(true);
		//?}
	}

	private static boolean invokes(MethodNode method, String owner, String name, String descriptor) {
		for (var instruction : method.instructions) {
			if (instruction instanceof MethodInsnNode call
				&& call.owner.equals(owner)
				&& call.name.equals(name)
				&& call.desc.equals(descriptor)) {
				return true;
			}
		}
		return false;
	}

	private static MethodNode method(ClassNode owner, String name) {
		return owner.methods.stream().filter(method -> method.name.equals(name)).findFirst().orElseThrow();
	}

	private static MethodNode method(ClassNode owner, String name, String descriptorPrefix) {
		return owner.methods.stream()
			.filter(method -> method.name.equals(name) && method.desc.startsWith(descriptorPrefix))
			.findFirst()
			.orElseThrow();
	}

	private ClassNode read(String name) throws Exception {
		try (InputStream input = getClass().getClassLoader().getResourceAsStream(name + ".class")) {
			assertNotNull(input, "Missing compiled class " + name);
			ClassNode node = new ClassNode(Opcodes.ASM9);
			new ClassReader(input).accept(node, 0);
			return node;
		}
	}
}
