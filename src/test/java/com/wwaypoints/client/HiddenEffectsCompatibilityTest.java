package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

class HiddenEffectsCompatibilityTest {
	@Test
	void nativeHudStillExposesTheEffectVisibilityHook() throws Exception {
		String hud = "net/minecraft/client/gui/Gui.class";
		String methodName = "renderEffects";
		//? if >=26.1
		//methodName = "extractEffects";
		//? if >=26.2
		//hud = "net/minecraft/client/gui/Hud.class";
		try (InputStream input = getClass().getClassLoader().getResourceAsStream(hud)) {
			assertNotNull(input);
			ClassNode owner = new ClassNode(Opcodes.ASM9);
			new ClassReader(input).accept(owner, ClassReader.SKIP_DEBUG);
			boolean found = false;
			for (var method : owner.methods) {
				if (!method.name.equals(methodName)) continue;
				for (var instruction : method.instructions) {
					if (instruction instanceof MethodInsnNode call && call.name.equals("showIcon")
						&& call.owner.equals("net/minecraft/world/effect/MobEffectInstance")
						&& call.desc.equals("()Z")) found = true;
				}
			}
			assertTrue(found, "The configured HUD hook must invoke effect icon visibility");
		}
	}
}
