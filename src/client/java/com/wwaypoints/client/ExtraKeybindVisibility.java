package com.wwaypoints.client;

import java.util.Arrays;
import net.minecraft.client.KeyMapping;

/** Filters display rows only; registered bindings and saved options remain intact. */
public final class ExtraKeybindVisibility {
    private ExtraKeybindVisibility() { }

    public static KeyMapping[] forControls(KeyMapping[] mappings, ModConfig config) {
        if (ExtraFeatures.enabled(config)) return mappings;
        return Arrays.stream(mappings).filter(mapping -> !isExtra(mapping.getName())).toArray(KeyMapping[]::new);
    }

    private static boolean isExtra(String name) {
        return "key.wwaypoints.toggle_sneak".equals(name) || "key.wwaypoints.sign_gui_popup_toggle".equals(name);
    }
}
