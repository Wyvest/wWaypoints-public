package com.wwaypoints.client;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Converts old vanilla Toggle users once, after the loaders have restored options.txt bindings. */
public final class SneakKeybindMigration {
    private static final String UNBOUND = "key.keyboard.unknown";
    private static long retryAfterMs;

    private SneakKeybindMigration() { }

    record Bindings(String hold, String toggle) { }

    static Bindings plan(boolean vanillaToggle, String hold, String toggle) {
        // An existing mod binding is an explicit user choice. A cleared hold binding also makes retries idempotent.
        if (!vanillaToggle || isUnbound(hold) || !isUnbound(toggle)) return new Bindings(hold, toggle);
        return new Bindings(UNBOUND, hold);
    }

    static Bindings planHoldRestore(String hold, String toggle) {
        return new Bindings(isUnbound(hold) && !isUnbound(toggle) ? toggle : hold, toggle);
    }

    /** Reconnect vanilla sneak before disabling extras; retain the mod key for later opt-in. */
    public static void restoreHoldIfNeeded(Minecraft client, KeyMapping toggle) {
        if (client == null || client.options == null || client.options.keyShift == null || toggle == null
            || !client.options.keyShift.isUnbound() || toggle.isUnbound()) return;
        try {
            var source = ModPaths.gameDir().resolve("options.txt");
            String original = Files.exists(source) ? Files.readString(source) : "";
            Bindings current = new Bindings(savedBinding(original, client.options.keyShift), savedBinding(original, toggle));
            Bindings next = planHoldRestore(current.hold(), current.toggle());
            if (current.equals(next)) return;
            var recovery = ModPaths.gameDir().resolve("wwaypoints-backups/options-before-extras-disabled-"
                + java.util.UUID.randomUUID() + ".txt");
            Map<String, String> binding = Map.of(client.options.keyShift.getName(), next.hold());
            BackupKeybindings.applyBindings(client, binding, binding.keySet(), recovery);
        } catch (IOException | RuntimeException failure) {
            throw new IllegalStateException("Could not restore vanilla sneak before disabling extra features.", failure);
        }
    }

    private static boolean isUnbound(String key) {
        //? if ornithe
        /*if ("0".equals(key)) return true; // 1.8.9 saves an unbound key as code 0*/
        return key == null || key.isBlank() || UNBOUND.equals(key.split(":", 2)[0]);
    }

    public static void tick(Minecraft client, ModConfig config, KeyMapping toggle) {
        if (config == null || config.sneakKeybindsMigrated || client == null || client.options == null
            || toggle == null || client.options.keyShift == null || System.currentTimeMillis() < retryAfterMs) return;
        if (client.options.keyMappings == null || Arrays.stream(client.options.keyMappings).noneMatch(key -> key == toggle)) return;
        var options = client.options;
        try {
            var source = ModPaths.gameDir().resolve("options.txt");
            String original = Files.exists(source) ? Files.readString(source) : "";
            Bindings current = new Bindings(savedBinding(original, options.keyShift), savedBinding(original, toggle));
            Bindings next = plan(options.toggleCrouch().get(), current.hold(), current.toggle());
            if (!current.equals(next)) {
                var recovery = ModPaths.gameDir().resolve("wwaypoints-backups/options-before-sneak-bindings.txt");
                Map<String, String> bindings = Map.of(options.keyShift.getName(), next.hold(), toggle.getName(), next.toggle());
                BackupKeybindings.applyBindings(client, bindings, bindings.keySet(), recovery);
            }
            config.sneakKeybindsMigrated = true;
            ConfigStorage.save(config);
        } catch (IOException | RuntimeException failure) {
            retryAfterMs = System.currentTimeMillis() + 5000L;
        }
    }

    private static String savedBinding(String original, KeyMapping mapping) {
        String prefix = "key_" + mapping.getName() + ":";
        return original.lines().filter(line -> line.startsWith(prefix)).map(line -> line.substring(prefix.length()))
            .findFirst().orElseGet(mapping::saveString);
    }
}
