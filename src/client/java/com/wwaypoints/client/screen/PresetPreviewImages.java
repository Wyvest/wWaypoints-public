package com.wwaypoints.client.screen;

import com.google.gson.JsonObject;
import com.wwaypoints.client.label.CustomIcons;
import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.*;

/** Owns temporary inbox textures; persistent installation occurs only after explicit acceptance. */
final class PresetPreviewImages implements AutoCloseable {
    private final List<String> handles = new ArrayList<>();
    void attach(LabelPreset preset, JsonObject snapshot) throws java.io.IOException {
        if (preset.composition.icon == null || !snapshot.has("customIcons")) return;
        String original = preset.composition.icon.customIconFile;
        JsonObject images = snapshot.getAsJsonObject("customIcons");
        if (!images.has(original)) return;
        String handle = CustomIcons.previewImage(Base64.getDecoder().decode(images.get(original).getAsString()));
        handles.add(handle);
        preset.composition.icon.customIconFile = handle;
    }
    @Override public void close() {
        for (String handle : handles) CustomIcons.closePreviewImage(handle);
        handles.clear();
    }
}
