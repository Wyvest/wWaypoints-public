package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

class PolicyChannelCompatibilityTest {
	@Test
	void forgePolicyChannelRemainsOptionalAcrossNetworkingApis() throws Exception {
		try (InputStream input = getClass().getClassLoader().getResourceAsStream(
			"com/wwaypoints/forge/WaypointsForgeClientEvents.class")) {
			assumeTrue(input != null, "Forge-only registration");
			ClassNode owner = new ClassNode(Opcodes.ASM9);
			new ClassReader(input).accept(owner, ClassReader.SKIP_DEBUG);
			var handler = owner.methods.stream()
				.filter(method -> method.name.equals("registerPolicyReceiver")).findFirst();
			assumeTrue(handler.isPresent(), "Classic Forge event adapter");
			boolean optional = false;
			boolean registered = false;
			for (var instruction : handler.get().instructions) {
				if (!(instruction instanceof MethodInsnNode call)) continue;
				if (call.name.equals("optional") || call.name.equals("acceptMissingOr")) optional = true;
				if (call.name.equals("eventNetworkChannel") || call.name.equals("payloadChannel")
					|| call.name.equals("newEventChannel")) {
					assertTrue(optional, "Servers without the optional policy channel must remain joinable");
					registered = true;
				}
			}
			assertTrue(registered, "Expected the policy channel to be registered");
		}
	}

	@Test
	void transitionalNeoForgePolicyChannelDoesNotRequireServerInstallation() throws Exception {
		try (InputStream input = getClass().getClassLoader().getResourceAsStream(
			"com/wwaypoints/neoforge/WaypointsNeoForgeClientEvents.class")) {
			assumeTrue(input != null, "NeoForge-only registration");
			ClassNode owner = new ClassNode(Opcodes.ASM9);
			new ClassReader(input).accept(owner, ClassReader.SKIP_DEBUG);
			var handler = owner.methods.stream()
				.filter(method -> method.name.equals("registerTransitionalPayloadHandler")).findFirst();
			assumeTrue(handler.isPresent(), "Only the 1.20.4 registrar uses this adapter");
			boolean optional = false;
			boolean registered = false;
			for (var instruction : handler.get().instructions) {
				if (!(instruction instanceof MethodInsnNode call)) continue;
				if (call.name.equals("optional")) optional = true;
				if (call.name.equals("play")) {
					assertTrue(optional, "Mark the policy channel optional before registering it");
					registered = true;
				}
			}
			assertTrue(registered, "Expected the policy channel to be registered");
		}
	}
}
