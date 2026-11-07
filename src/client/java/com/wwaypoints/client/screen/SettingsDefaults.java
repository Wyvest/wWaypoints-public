package com.wwaypoints.client.screen;

import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModConfig;
import java.util.function.BooleanSupplier;

final class SettingsDefaults {
    static final ModConfig CONFIG = ConfigStorage.createDefaultConfig();
    private SettingsDefaults() { }
    static BooleanSupplier toggle(BooleanSupplier getter, boolean defaultValue) {
        return new Toggle(getter, getter, defaultValue);
    }
    static BooleanSupplier toggle(BooleanSupplier display, BooleanSupplier stored, boolean defaultValue) {
        return new Toggle(display, stored, defaultValue);
    }
    record Toggle(BooleanSupplier getter, BooleanSupplier stored, boolean defaultValue) implements BooleanSupplier {
        public boolean getAsBoolean() { return getter.getAsBoolean(); }
    }
}
