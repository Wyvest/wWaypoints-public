package com.wwaypoints.client;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PolyPlusKeybindCompatibilityTest {
	@Test
	void presetKeyGetterRetainsThePublicStaticSignaturePolyPlusUses() throws Exception {
		try (InputStream input = getClass().getClassLoader().getResourceAsStream("com/wwaypoints/WaypointsClient.class")) {
			assertNotNull(input);
			ClassNode client = new ClassNode();
			new ClassReader(input).accept(client, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);

			int publicStatic = Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC;
			assertTrue(client.methods.stream().anyMatch(method ->
				method.name.equals("getPresetCreateWaypointKeys")
					&& method.desc.equals("()Ljava/util/Collection;")
					&& (method.access & publicStatic) == publicStatic
			), "PolyPlus 2.6.2 requires public static WaypointsClient.getPresetCreateWaypointKeys() returning Collection");
		}
	}
}
