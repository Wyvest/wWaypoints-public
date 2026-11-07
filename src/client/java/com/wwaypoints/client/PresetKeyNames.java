package com.wwaypoints.client;

import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.*;

/** Stable names shared by registration and portable key-binding capture. */
final class PresetKeyNames {
    private PresetKeyNames() {}

    static String displayName(LabelPreset preset) {
        String name = LabelPresetStore.displayName(preset);
        return name == null || name.isBlank() || "No presets".equals(name) ? "Preset" : name.trim();
    }

    static Map<String, Integer> counts(Collection<LabelPreset> presets) {
        Map<String, Integer> counts = new HashMap<>();
        for (LabelPreset preset : presets) if (preset != null && preset.id != null && !preset.id.isBlank())
            counts.merge(displayName(preset), 1, Integer::sum);
        return counts;
    }

    static String description(LabelPreset preset, Map<String, Integer> counts, Set<String> used) {
        String name = displayName(preset), base = name + " Waypoint", description = base;
        if (counts.getOrDefault(name, 0) > 1) description = base + " (" + shortId(preset.id) + ")";
        int suffix = 2;
        while (used.contains(description)) description = base + " " + suffix++;
        used.add(description);
        return description;
    }

    static String shortId(String id) {
        String normalized = sanitizeId(id);
        return normalized.length() > 8 ? normalized.substring(0, 8) : normalized;
    }

    static String sanitizeId(String id) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < id.length(); i++) {
            char c = Character.toLowerCase(id.charAt(i));
            result.append(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' ? c : '_');
        }
        return result.isEmpty() ? "preset" : result.toString();
    }
}
