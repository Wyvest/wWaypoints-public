package com.wwaypoints.client;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
//? if !ornithe {
import net.minecraft.client.OptionInstance;
//?}
import net.minecraft.client.Options;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;
import static org.junit.jupiter.api.Assertions.*;

final class ExtraFeaturesTest {
    //? if >=1.21.9 {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
        Identifier.fromNamespaceAndPath("wwaypoints", "extra_features_test"));
    //?} else
    //private static final String CATEGORY = "key.categories.wwaypoints.extra_features_test";

    @Test void newUsersAndExplicitOptOutStayOffAcrossSettingsRoundTrips() {
        ModConfig config = ConfigStorage.createDefaultConfig();
        assertFalse(ExtraFeatures.enabled(config));
        config.nickHider = true;
        config.signGuiPopup = false;
        assertFalse(ExtraFeatures.enabled(ConfigStorage.fromJson(ConfigStorage.toSettingsJson(config))));
        config.extrasEnabled = true;
        assertTrue(ExtraFeatures.enabled(ConfigStorage.fromJson(ConfigStorage.toSettingsJson(config))));
        assertFalse(ExtraFeatures.enabled(ConfigStorage.fromJson("{}")));
    }

    @Test void activeLegacyExtrasAreAdoptedWithoutChangingIndividualPreferences() {
        for (String json : java.util.List.of("{\"signGuiPopup\":false}", "{\"nickHider\":true}",
            "{\"sneakKeybindOverrides\":true}", "{\"toggleSneakIndicatorMode\":\"ALWAYS\"}")) {
            assertTrue(ExtraFeatures.enabled(ConfigStorage.fromJson(json)), json);
        }
        // None of these values show that the player used extras.
        for (String json : java.util.List.of("{\"showHiddenPotionEffectsOnHud\":true}", "{\"crawlToggleSneakIndicator\":true}",
            "{\"toggleSneakImprovements\":false}", "{\"toggleSneakBetterInteractions\":false}",
            "{\"showHiddenPotionEffectsOnHud\":true,\"toggleSneakStaySneakedInContainers\":false,"
                + "\"toggleSneakBetterInteractions\":false,\"toggleSneakIndicatorMode\":\"OFF\"}")) {
            assertFalse(ExtraFeatures.enabled(ConfigStorage.fromJson(json)), json);
        }
        ModConfig sign = ConfigStorage.fromJson("{\"signGuiPopup\":false}");
        assertFalse(sign.signGuiPopup);
        sign.extrasEnabled = false;
        assertFalse(ServerFeaturePolicy.suppressesSignEditor(sign));
        assertFalse(sign.signGuiPopup);
    }

    @Test void defaultAdvancedOptionsAwaitExistingBindingsRatherThanOptingEveryoneIn() {
        ModConfig config = new ModConfig();
        config.toggleSneakStaySneakedInContainers = true;
        config.toggleSneakBetterInteractions = true;
        assertTrue(ExtraFeatures.migrate(JsonParser.parseString("{}").getAsJsonObject(), config));
        assertNull(config.extrasEnabled);
        assertFalse(ConfigStorage.toJson(config).contains("extrasEnabled"));
        assertTrue(ExtraFeatures.resolveLegacyBindings(config, false, false));
        assertFalse(ExtraFeatures.enabled(config));
        assertFalse(ExtraFeatures.resolveLegacyBindings(config, true, true));
        assertFalse(ExtraFeatures.enabled(config));
        for (int binding = 0; binding < 2; binding++) {
            config.extrasEnabled = null;
            assertTrue(ExtraFeatures.resolveLegacyBindings(config, binding == 0, binding == 1));
            assertTrue(ExtraFeatures.enabled(config));
        }
    }

    @Test void recheckTurnsOffExtrasThatOnlyTheLegacyMigrationEnabled() {
        ModConfig adopted = ConfigStorage.fromJson("{\"extrasEnabled\":true,\"singleWaypointDefaults\":{},"
            + "\"showHiddenPotionEffectsOnHud\":true,\"toggleSneakStaySneakedInContainers\":false,\"toggleSneakBetterInteractions\":false}");
        assertFalse(adopted.extrasRechecked);
        assertTrue(ExtraFeatures.wronglyAdopted(adopted, false, false));
        assertFalse(ExtraFeatures.wronglyAdopted(adopted, true, false));
        assertFalse(ExtraFeatures.wronglyAdopted(adopted, false, true));
        adopted.nickHider = true;
        assertFalse(ExtraFeatures.wronglyAdopted(adopted, false, false));
        adopted.extrasEnabled = false;
        assertFalse(ExtraFeatures.wronglyAdopted(adopted, false, false));
        ModConfig fresh = ConfigStorage.fromJson("{\"extrasEnabled\":true}");
        assertFalse(ExtraFeatures.wronglyAdopted(fresh, false, false));
        assertTrue(ConfigStorage.createDefaultConfig().extrasRechecked);
        assertTrue(ConfigStorage.fromJson("{\"extrasEnabled\":true,\"extrasRechecked\":true}").extrasRechecked);
    }

    @Test void tickRechecksOnceAndKeepsALaterChoiceAfterReload(@TempDir Path gameDir) throws Exception {
        ModPaths.setGameDirOverrideForTests(gameDir);
        SaveMigration.resetForTests();
        try {
            Files.createDirectories(ConfigStorage.getPath().getParent());
            Files.writeString(ConfigStorage.getPath(), "{\"extrasEnabled\":true,\"singleWaypointDefaults\":{}}");
            KeyMapping toggle = unbound("key.wwaypoints.test.recheck_toggle");
            KeyMapping sign = unbound("key.wwaypoints.test.recheck_sign");
            Minecraft client = client(toggle, sign);

            ModConfig config = ConfigStorage.load();
            assertTrue(ExtraFeatures.enabled(config));
            ExtraFeatures.tick(client, config, toggle, sign);
            assertFalse(ExtraFeatures.enabled(config));

            config = ConfigStorage.load();
            assertFalse(ExtraFeatures.enabled(config));
            config.extrasEnabled = true;
            ConfigStorage.save(config);

            config = ConfigStorage.load();
            assertNotNull(config.legacySingleWaypointDefaults);
            ExtraFeatures.tick(client, config, toggle, sign);
            assertTrue(ExtraFeatures.enabled(config));
        } finally {
            SaveMigration.resetForTests();
            ModPaths.setGameDirOverrideForTests(null);
        }
    }

    @Test void untouched053SaveWithVanillaToggleSneakStaysOff(@TempDir Path gameDir) throws Exception {
        ModPaths.setGameDirOverrideForTests(gameDir);
        SaveMigration.resetForTests();
        try {
            Files.createDirectories(ConfigStorage.getPath().getParent());
            Files.writeString(ConfigStorage.getPath(), "{\"singleWaypointDefaults\":{},\"signGuiPopup\":true,"
                + "\"sneakKeybindOverrides\":false,\"crawlToggleSneakIndicator\":true,\"showHiddenPotionEffectsOnHud\":true}");
            KeyMapping toggle = unbound("key.wwaypoints.test.legacy_toggle");
            KeyMapping sign = unbound("key.wwaypoints.test.legacy_sign");

            ModConfig config = ConfigStorage.load();
            assertNull(config.extrasEnabled);
            assertFalse(Files.readString(ConfigStorage.getPath()).contains("\"extrasEnabled\": true"));
            ExtraFeatures.tick(client(toggle, sign), config, toggle, sign);
            assertFalse(ExtraFeatures.enabled(config));
            assertFalse(config.sneakKeybindsMigrated);
        } finally {
            SaveMigration.resetForTests();
            ModPaths.setGameDirOverrideForTests(null);
        }
    }

    @Test void explicitOptOutWinsOverOldBindingsAndSettings() {
        ModConfig config = ConfigStorage.fromJson("{\"extrasEnabled\":false,\"nickHider\":true,\"signGuiPopup\":false}");
        assertFalse(ExtraFeatures.enabled(config));
        assertFalse(ExtraFeatures.resolveLegacyBindings(config, true, true));
        assertFalse(ExtraFeatures.migrate(JsonParser.parseString("{\"extrasEnabled\":false}").getAsJsonObject(), config));
        assertTrue(config.nickHider);
        assertFalse(config.signGuiPopup);
    }

    private static KeyMapping unbound(String name) {
        return new KeyMapping(name, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), CATEGORY);
    }

    private static Minecraft client(KeyMapping... mappings) throws Exception {
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Unsafe unsafe = (Unsafe) unsafeField.get(null);
        Options options = (Options) unsafe.allocateInstance(Options.class);
        set(options, Options.class, "keyMappings", mappings);
        //? if !ornithe {
        set(options, Options.class, "toggleCrouch", OptionInstance.createBoolean("key.sneak", true));
        //?}
        Minecraft client = (Minecraft) unsafe.allocateInstance(Minecraft.class);
        set(client, Minecraft.class, "options", options);
        return client;
    }

    private static void set(Object target, Class<?> owner, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
