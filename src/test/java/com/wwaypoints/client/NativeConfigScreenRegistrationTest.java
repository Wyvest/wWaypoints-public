package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;

class NativeConfigScreenRegistrationTest {
	@Test
	void nativeLoaderRegistersSettingsScreenFactory() throws Exception {
		String helper = activeHelper();
		assumeTrue(helper != null, "Fabric exposes settings through Mod Menu instead");
		ClassNode owner = readClass(helper);
		var register = owner.methods.stream().filter(method -> method.name.equals("register")).findFirst().orElseThrow();
		boolean registersExtension = false;
		boolean declaresNativeFactory = false;
		for (var instruction : register.instructions) {
			if (instruction instanceof MethodInsnNode call && call.name.equals("registerExtensionPoint")) {
				registersExtension = true;
			}
			if (instruction instanceof LdcInsnNode constant && constant.cst instanceof Type type) {
				String name = type.getInternalName();
				if (name.endsWith("ConfigScreenHandler$ConfigScreenFactory") || name.endsWith("IConfigScreenFactory")) {
					declaresNativeFactory = true;
				}
			}
		}
		assertTrue(registersExtension, "Register the config factory with the native mod container");
		assertTrue(declaresNativeFactory, "Use the config factory type for this loader generation");

		var create = owner.methods.stream().filter(method -> method.name.equals("create")).findFirst().orElseThrow();
		assertEquals("(Lnet/minecraft/client/gui/screens/Screen;)Lnet/minecraft/client/gui/screens/Screen;", create.desc);
		boolean createsSettings = false;
		boolean passesParent = false;
		for (var instruction : create.instructions) {
			if (instruction instanceof TypeInsnNode type && type.getOpcode() == Opcodes.NEW
				&& type.desc.equals("com/wwaypoints/client/screen/SettingsScreen")) {
				createsSettings = true;
			}
			if (instruction instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKESPECIAL
				&& call.owner.equals("com/wwaypoints/client/screen/SettingsScreen")
				&& call.name.equals("<init>")
				&& call.desc.equals("(Lnet/minecraft/client/gui/screens/Screen;)V")) {
				passesParent = true;
			}
		}
		assertTrue(createsSettings && passesParent, "Open SettingsScreen with the native Mods screen as its parent");
	}

	private String activeHelper() {
		for (String name : new String[] {
			"com/wwaypoints/neoforge/WaypointsNeoForgeConfigScreen.class",
			"com/wwaypoints/forge/WaypointsForgeConfigScreen.class"
		}) {
			if (getClass().getClassLoader().getResource(name) != null) return name;
		}
		return null;
	}

	private ClassNode readClass(String resource) throws Exception {
		try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
			ClassNode owner = new ClassNode(Opcodes.ASM9);
			new ClassReader(input).accept(owner, ClassReader.SKIP_DEBUG);
			return owner;
		}
	}
}
