package com.wwaypoints.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SneakKeybindMigrationTest {
    private static final String UNBOUND = "key.keyboard.unknown";

    @Test void holdUsersRetainTheirOriginalBinding() {
        assertEquals(new SneakKeybindMigration.Bindings("key.keyboard.c", UNBOUND),
            SneakKeybindMigration.plan(false, "key.keyboard.c", UNBOUND));
    }

    @Test void vanillaToggleMovesTheKeyAndClearsHold() {
        assertEquals(new SneakKeybindMigration.Bindings(UNBOUND, "key.keyboard.left.shift"),
            SneakKeybindMigration.plan(true, "key.keyboard.left.shift", UNBOUND));
        assertEquals(new SneakKeybindMigration.Bindings(UNBOUND, "key.mouse.4"),
            SneakKeybindMigration.plan(true, "key.mouse.4", UNBOUND));
        assertEquals(new SneakKeybindMigration.Bindings(UNBOUND, "key.keyboard.c:SHIFT"),
            SneakKeybindMigration.plan(true, "key.keyboard.c:SHIFT", UNBOUND + ":NONE"));
    }

    @Test void migrationKeepsAnExplicitModBindingAndIsIdempotent() {
        var custom = new SneakKeybindMigration.Bindings("key.keyboard.c", "key.keyboard.v");
        assertEquals(custom, SneakKeybindMigration.plan(true, custom.hold(), custom.toggle()));
        var migrated = SneakKeybindMigration.plan(true, "key.keyboard.c", UNBOUND);
        assertEquals(migrated, SneakKeybindMigration.plan(true, migrated.hold(), migrated.toggle()));
        assertEquals(new SneakKeybindMigration.Bindings(UNBOUND, UNBOUND),
            SneakKeybindMigration.plan(true, UNBOUND, UNBOUND));
    }

    @Test void migrationMergePreservesTheSavedModeAndUnrelatedOptions() {
        String original = "toggleCrouch:true\nsoundCategory_master:0.37\nkey_key.sneak:key.keyboard.c:SHIFT\n"
            + "key_key.wwaypoints.toggle_sneak:key.keyboard.unknown:NONE\n";
        var next = SneakKeybindMigration.plan(true, "key.keyboard.c:SHIFT", UNBOUND + ":NONE");
        var bindings = java.util.Map.of("key.sneak", next.hold(), "key.wwaypoints.toggle_sneak", next.toggle());
        String merged = BackupKeybindings.merge(original, bindings, bindings.keySet());
        assertTrue(merged.contains("toggleCrouch:true\n"));
        assertTrue(merged.contains("soundCategory_master:0.37\n"));
        assertTrue(merged.contains("key_key.sneak:" + UNBOUND + "\n"));
        assertTrue(merged.contains("key_key.wwaypoints.toggle_sneak:key.keyboard.c:SHIFT\n"));
        assertEquals(merged, BackupKeybindings.merge(merged, bindings, bindings.keySet()));
    }

    @Test void freshAndImportedSettingsDoNotRemigrateBindings() {
        assertTrue(ConfigStorage.createDefaultConfig().sneakKeybindsMigrated);
        assertTrue(ConfigStorage.fromJson("{}").sneakKeybindsMigrated);
        assertFalse(new com.google.gson.Gson().fromJson("{}", ModConfig.class).sneakKeybindsMigrated);
    }
    @Test void disablingExtrasRestoresMissingVanillaKeyAndPreservesExplicitKeys() {
        for (String toggle : java.util.List.of("key.keyboard.c:SHIFT", "key.mouse.4", "scancode.42")) {
            assertEquals(new SneakKeybindMigration.Bindings(toggle, toggle),
                SneakKeybindMigration.planHoldRestore(UNBOUND + ":NONE", toggle));
            assertEquals(new SneakKeybindMigration.Bindings("key.keyboard.left.shift", toggle),
                SneakKeybindMigration.planHoldRestore("key.keyboard.left.shift", toggle));
        }
        assertEquals(new SneakKeybindMigration.Bindings(UNBOUND, UNBOUND),
            SneakKeybindMigration.planHoldRestore(UNBOUND, UNBOUND));
    }

    @Test void disablingExtrasOnlyMergesTheVanillaKeyAndKeepsNativeModeAndModBinding() {
        String original = "toggleCrouch:true\nsoundCategory_master:0.37\nkey_key.sneak:" + UNBOUND + "\n"
            + "key_key.wwaypoints.toggle_sneak:key.keyboard.c:SHIFT\n";
        var next = SneakKeybindMigration.planHoldRestore(UNBOUND, "key.keyboard.c:SHIFT");
        var binding = java.util.Map.of("key.sneak", next.hold());
        String merged = BackupKeybindings.merge(original, binding, binding.keySet());
        assertTrue(merged.contains("toggleCrouch:true\n"));
        assertTrue(merged.contains("soundCategory_master:0.37\n"));
        assertTrue(merged.contains("key_key.sneak:key.keyboard.c:SHIFT\n"));
        assertTrue(merged.contains("key_key.wwaypoints.toggle_sneak:key.keyboard.c:SHIFT\n"));
        assertEquals(merged, BackupKeybindings.merge(merged, binding, binding.keySet()));
    }

}
