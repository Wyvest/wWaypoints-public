package com.wwaypoints.client;

import com.google.gson.JsonObject;
import java.util.Arrays;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Shared opt-in and one-time adoption of already configured extras. */
public final class ExtraFeatures {
    private ExtraFeatures() { }

    public static boolean enabled(ModConfig config) {
        return config != null && Boolean.TRUE.equals(config.extrasEnabled);
    }

    /** Imports and settings resets must leave vanilla sneak usable when they turn Extras off. */
    public static ModConfig prepareReplacement(ModConfig previous, ModConfig next, KeyMapping toggle) {
        if (enabled(previous) && !enabled(next)) {
            Minecraft client = Minecraft.getInstance();
            SneakKeybindMigration.restoreHoldIfNeeded(client, toggle);
            ToggleSneakService.forceDisable(client);
        }
        return next;
    }

    static boolean migrate(JsonObject source, ModConfig config) {
        if (source.has("extrasEnabled") && !source.get("extrasEnabled").isJsonNull()) return false;
        // Null is deliberately omitted by Gson until restored options can establish existing bindings.
        config.extrasEnabled = configured(config) ? Boolean.TRUE : null;
        return true;
    }

    /**
     * Settings a player had to change on purpose. Old releases always saved
     * {@code showHiddenPotionEffectsOnHud=true}, and the toggleSneakImprovements migration writes both
     * advanced sneak options, so those values say nothing about whether the player used extras.
     */
    static boolean configured(ModConfig config) {
        return !config.signGuiPopup || config.nickHider || config.sneakKeybindOverrides
            || config.crawlToggleSneakIndicator
            || config.toggleSneakIndicatorMode != null && config.toggleSneakIndicatorMode != ModConfig.ToggleSneakIndicatorMode.OFF;
    }

    /** Whether Extras was only switched on by the earlier migration that adopted every legacy config. */
    static boolean wronglyAdopted(ModConfig config, boolean toggleBound, boolean signBound, boolean vanillaToggle) {
        return enabled(config) && !configured(config) && !toggleBound && !signBound && !vanillaToggle;
    }

    static boolean resolveLegacyBindings(ModConfig config, boolean toggleBound, boolean signBound, boolean vanillaToggle) {
        if (config.extrasEnabled != null) return false;
        config.extrasEnabled = toggleBound || signBound || vanillaToggle;
        return true;
    }

    public static void tick(Minecraft client, ModConfig config, KeyMapping toggle, KeyMapping sign) {
        if (config == null || client == null || client.options == null) return;
        if (config.extrasEnabled == null || !config.extrasRechecked) {
            if (toggle == null || sign == null || client.options.keyMappings == null
                || Arrays.stream(client.options.keyMappings).noneMatch(key -> key == toggle)) return;
            boolean toggleBound = !toggle.isUnbound();
            boolean signBound = !sign.isUnbound();
            boolean vanillaToggle = client.options.toggleCrouch().get();
            resolveLegacyBindings(config, toggleBound, signBound, vanillaToggle);
            // An unbound toggle with vanilla Hold means SneakKeybindMigration never moved the sneak key.
            if (!config.extrasRechecked && wronglyAdopted(config, toggleBound, signBound, vanillaToggle)) {
                config.extrasEnabled = false;
                ToggleSneakService.forceDisable(client);
            }
            config.extrasRechecked = true;
            ConfigStorage.save(config);
        }
        if (enabled(config)) SneakKeybindMigration.tick(client, config, toggle);
    }
}
