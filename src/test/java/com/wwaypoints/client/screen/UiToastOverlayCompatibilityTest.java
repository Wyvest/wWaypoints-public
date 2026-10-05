package com.wwaypoints.client.screen;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import static org.junit.jupiter.api.Assertions.*;

class UiToastOverlayCompatibilityTest {
	@Test void generatedMixinRunsAfterTheNativeToastPassAndUsesItsFullSlotExtent() throws Exception {
		var loader = getClass().getClassLoader();
		try (var input = loader.getResourceAsStream("wwaypoints.client.mixins.json")) {
			assertNotNull(input);
			var config = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
			assertTrue(config.getAsJsonArray("client").asList().stream()
				.anyMatch(value -> "ToastOverlayMixin".equals(value.getAsString())));
			assertFalse(config.getAsJsonArray("client").asList().stream()
				.anyMatch(value -> "ScreenToastOverlayMixin".equals(value.getAsString())));
		}
		ClassNode mixin = readClass("com/wwaypoints/client/mixin/ToastOverlayMixin");
		var target = mixin.invisibleAnnotations.stream()
			.filter(value -> value.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")).findFirst().orElseThrow();
		@SuppressWarnings("unchecked")
		List<Type> owners = (List<Type>) target.values.get(target.values.indexOf("value") + 1);
		ClassNode nativeToasts = readClass(owners.get(0).getInternalName());
		assertTrue(nativeToasts.fields.stream().anyMatch(field -> field.name.equals("occupiedSlots")
			&& field.desc.equals("Ljava/util/BitSet;")));
		var injection = mixin.methods.stream().filter(method -> method.name.equals("wwaypoints$renderNotices"))
			.findFirst().orElseThrow();
		var annotation = injection.visibleAnnotations.stream()
			.filter(value -> value.desc.equals("Lorg/spongepowered/asm/mixin/injection/Inject;"))
			.findFirst().orElseThrow();
		@SuppressWarnings("unchecked")
		List<String> names = (List<String>) annotation.values.get(annotation.values.indexOf("method") + 1);
		String descriptor = injection.desc.replace("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;", "");
		assertTrue(nativeToasts.methods.stream().anyMatch(method -> names.contains(method.name) && method.desc.equals(descriptor)));
		boolean usesExtent = false;
		for (var instruction : injection.instructions) {
			if (instruction instanceof MethodInsnNode call && call.owner.equals("java/util/BitSet") && call.name.equals("length")) usesExtent = true;
		}
		assertTrue(usesExtent, "Slot cardinality would overlap lower toasts when an earlier slot becomes free");
	}

	private ClassNode readClass(String name) throws Exception {
		try (var input = getClass().getClassLoader().getResourceAsStream(name + ".class")) {
			assertNotNull(input, name);
			ClassNode node = new ClassNode(Opcodes.ASM9);
			new ClassReader(input).accept(node, ClassReader.SKIP_DEBUG);
			return node;
		}
	}
}
