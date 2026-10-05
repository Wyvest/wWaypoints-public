package com.wwaypoints.client;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.KeybindContents;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

final class SignTextPrivacyTest {
	@Test
	void exposesProbeComponentsOnlyWithBothExplicitDeveloperLaunchProperties() {
		String expose = System.getProperty("wwaypoints.exposeTranslationKeys");
		String developer = System.getProperty("wwaypoints.devCommands");
		Component input = Component.translatableWithFallback("wwaypoints.testing", "visible")
			.append(Component.keybind("key.wwaypoints.open_menu"));
		try {
			System.setProperty("wwaypoints.exposeTranslationKeys", "true");
			System.setProperty("wwaypoints.devCommands", "false");
			assertNotSame(input, SignTextPrivacy.sanitize(input));
			System.setProperty("wwaypoints.devCommands", "true");
			assertSame(input, SignTextPrivacy.sanitize(input));
			System.clearProperty("wwaypoints.exposeTranslationKeys");
			assertNotSame(input, SignTextPrivacy.sanitize(input));
		} finally {
			if (expose == null) System.clearProperty("wwaypoints.exposeTranslationKeys");
			else System.setProperty("wwaypoints.exposeTranslationKeys", expose);
			if (developer == null) System.clearProperty("wwaypoints.devCommands");
			else System.setProperty("wwaypoints.devCommands", developer);
		}
	}

	@Test
	void hidesEveryPackagedTranslationEvenWhenTheClientCanResolveIt() throws Exception {
		Language original = Language.getInstance();
		Language.inject(new Language() {
			public String getOrDefault(String key, String fallback) { return key.contains("wwaypoints") ? "PRIVATE" : original.getOrDefault(key, fallback); }
			public boolean has(String key) { return key.contains("wwaypoints") || original.has(key); }
			public boolean isDefaultRightToLeft() { return original.isDefaultRightToLeft(); }
			public FormattedCharSequence getVisualOrder(FormattedText text) { return original.getVisualOrder(text); }
		});
		try {
			var keys = com.google.gson.JsonParser.parseString(Files.readString(
				Path.of("src/main/resources/assets/wwaypoints/lang/en_us.json"))).getAsJsonObject().keySet();
			for (String key : keys) {
				assertEquals("PRIVATE", Component.translatable(key).getString());
				assertEquals(key, SignTextPrivacy.sanitize(Component.translatable(key)).getString());
				assertEquals("fallback", SignTextPrivacy.sanitize(Component.translatableWithFallback(key, "fallback")).getString());
			}
		} finally {
			Language.inject(original);
		}
	}

	@Test
	void protectsNestedArgumentsSiblingsAndDynamicPresetKeysWithoutMutatingInput() {
		Component input = Component.translatableWithFallback("server.example", "[%s]",
			Component.translatableWithFallback("key.wwaypoints.open_menu", "absent"))
			.append(Component.keybind("key.wwaypoints.create_preset.custom"));
		Component protectedText = SignTextPrivacy.sanitize(input);
		assertEquals("[absent]key.wwaypoints.create_preset.custom", protectedText.getString());
		assertTrue(input.getSiblings().get(0).getContents() instanceof KeybindContents);
	}

	@Test
	void matchesVanillaMissingKeyFallbackFormatting() {
		for (String template : new String[]{"%2$s / %s / %%", "%d", "%0$s", "%3$s", "dangling %", "%999999999999$s"}) {
			Component vanilla = Component.translatableWithFallback("server.missing", template, "one", "two");
			Component probe = Component.translatableWithFallback("wwaypoints.setting.missing", template, "one", "two");
			assertEquals(vanilla.getString(), SignTextPrivacy.sanitize(probe).getString(), template);
		}
	}

	@Test
	void preservesOrdinaryComponentsAndOtherNamespaces() {
		Component input = Component.literal("key.wwaypoints.open_menu")
			.append(Component.translatable("gui.done")).append(Component.keybind("key.jump"));
		assertEquals(input.getString(), SignTextPrivacy.sanitize(input).getString());
		assertEquals(input.getStyle(), SignTextPrivacy.sanitize(input).getStyle());
		assertSame(input, SignTextPrivacy.sanitize(input));
	}

	@Test
	void registersBothNativeSignGettersInTheRuntimeDescriptor() throws Exception {
		assertNotNull(getClass().getResource("/wwaypoints.client.mixins.json"));
		String descriptor = new String(getClass().getResourceAsStream("/wwaypoints.client.mixins.json").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		assertTrue(descriptor.contains("\"SignTextPrivacyMixin\""));
		//? if >=26.3 {
		/*assertEquals(java.util.List.class, net.minecraft.world.level.block.entity.SignText.class.getDeclaredMethod("getMessages", boolean.class).getReturnType());
		*///?} else {
		assertEquals(Component.class, net.minecraft.world.level.block.entity.SignText.class.getDeclaredMethod("getMessage", int.class, boolean.class).getReturnType());
		assertEquals(Component[].class, net.minecraft.world.level.block.entity.SignText.class.getDeclaredMethod("getMessages", boolean.class).getReturnType());
		//?}
	}

	@Test
	void registersAnvilProtectionAtBothNativeNameResolutionSites() throws Exception {
		String descriptor = new String(getClass().getResourceAsStream("/wwaypoints.client.mixins.json").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		assertTrue(descriptor.contains("\"AnvilTextPrivacyMixin\""));
		// FML puts Minecraft in a separate module; resolve bytes through their owning class.
		try (var stream = net.minecraft.client.gui.screens.inventory.AnvilScreen.class.getResourceAsStream("AnvilScreen.class")) {
			assertNotNull(stream);
			var node = new org.objectweb.asm.tree.ClassNode();
			new org.objectweb.asm.ClassReader(stream).accept(node, 0);
			for (String name : new String[]{"slotChanged", "onNameChanged"}) {
				var method = node.methods.stream().filter(candidate -> candidate.name.equals(name)).findFirst().orElseThrow();
				boolean resolvesName = false;
				for (var instruction : method.instructions) {
					if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode call
						&& call.owner.equals("net/minecraft/network/chat/Component")
						&& call.name.equals("getString") && call.desc.equals("()Ljava/lang/String;")) resolvesName = true;
				}
				assertTrue(resolvesName, name + " must retain the name-resolution injection target");
			}
		}
	}
}
