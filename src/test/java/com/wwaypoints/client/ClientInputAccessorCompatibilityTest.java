package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;

final class ClientInputAccessorCompatibilityTest {
	@Test
	void accessorFieldsExistWithMatchingTypesInThisMinecraftVersion() throws Exception {
		ClassLoader loader = getClass().getClassLoader();
		try (InputStream input = loader.getResourceAsStream(
			"com/wwaypoints/client/mixin/ClientInputAccessor.class")) {
			assumeTrue(input != null, "Minecraft before 1.21.2 uses the legacy input class");
			ClassNode accessor = new ClassNode(Opcodes.ASM9);
			new ClassReader(input).accept(accessor, ClassReader.SKIP_CODE);
			Map<String, String> fields = new HashMap<>();
			try (InputStream target = loader.getResourceAsStream("net/minecraft/client/player/ClientInput.class")) {
				assertNotNull(target);
				ClassNode minecraft = new ClassNode(Opcodes.ASM9);
				new ClassReader(target).accept(minecraft, ClassReader.SKIP_CODE);
				minecraft.fields.forEach(field -> fields.put(field.name, field.desc));
			}
			int checked = 0;
			for (var method : accessor.methods) {
				if (method.visibleAnnotations == null) continue;
				for (var annotation : method.visibleAnnotations) {
					if (!annotation.desc.equals("Lorg/spongepowered/asm/mixin/gen/Accessor;")) continue;
					String field = (String) annotation.values.get(annotation.values.indexOf("value") + 1);
					Type methodType = Type.getMethodType(method.desc);
					Type fieldType = methodType.getReturnType().equals(Type.VOID_TYPE)
						? methodType.getArgumentTypes()[0] : methodType.getReturnType();
					assertEquals(fieldType.getDescriptor(), fields.get(field), "Invalid input accessor: " + field);
					checked++;
				}
			}
			assertTrue(checked > 0, "Expected input field accessors to be checked");
		}
	}
}
