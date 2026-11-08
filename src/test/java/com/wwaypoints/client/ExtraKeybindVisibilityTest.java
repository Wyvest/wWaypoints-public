package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import static org.junit.jupiter.api.Assertions.*;

final class ExtraKeybindVisibilityTest {
    //? if >=1.21.9 {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
        Identifier.fromNamespaceAndPath("wwaypoints", "extras_visibility_test"));
    //?} else
    //private static final String CATEGORY = "key.categories.wwaypoints.extras_visibility_test";

    @Test void disabledExtrasHideOnlyTheirRowsAndRetainAllRegisteredMappings() {
        KeyMapping sneak = mapping("key.sneak"), waypoint = mapping("key.wwaypoints.open_menu");
        KeyMapping toggle = mapping("key.wwaypoints.toggle_sneak"), sign = mapping("key.wwaypoints.sign_gui_popup_toggle");
        KeyMapping unrelated = mapping("key.other_mod.extra");
        KeyMapping[] registered = {sneak, toggle, waypoint, sign, unrelated};
        ModConfig config = new ModConfig();
        assertArrayEquals(new KeyMapping[] {sneak, waypoint, unrelated}, ExtraKeybindVisibility.forControls(registered, config));
        assertArrayEquals(new KeyMapping[] {sneak, toggle, waypoint, sign, unrelated}, registered);
        config.extrasEnabled = true;
        assertSame(registered, ExtraKeybindVisibility.forControls(registered, config));
    }

    @Test void nativeConstructorHasTheReadBeforeBuildingRowsAndHookIsRegistered() throws Exception {
        //? if >=1.21
        String owner = "net/minecraft/client/gui/screens/options/controls/KeyBindsList";
        //? if <1.21
        //String owner = "net/minecraft/client/gui/screens/controls/KeyBindsList";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(owner + ".class")) {
            assertNotNull(input, owner);
            ClassNode nativeList = new ClassNode();
            new ClassReader(input).accept(nativeList, 0);
            int reads = 0;
            for (var method : nativeList.methods) {
                if (!method.name.equals("<init>")) continue;
                for (var instruction : method.instructions) {
                    if (instruction instanceof FieldInsnNode field && field.getOpcode() == Opcodes.GETFIELD
                        && field.owner.equals("net/minecraft/client/Options") && field.name.equals("keyMappings")
                        && field.desc.equals("[Lnet/minecraft/client/KeyMapping;")) reads++;
                }
            }
            assertEquals(1, reads, "The display-only redirect must match exactly one native constructor read.");
        }
        for (String file : java.util.List.of("build.mixin-resources.gradle.kts", "src/client/resources/wwaypoints.client.mixins.json")) {
            assertTrue(Files.readString(Path.of(file)).contains("\"KeyBindsListExtrasMixin\""));
        }
    }

    private static KeyMapping mapping(String name) {
        return new KeyMapping(name, InputConstants.Type.KEYSYM, -1, CATEGORY);
    }
}
