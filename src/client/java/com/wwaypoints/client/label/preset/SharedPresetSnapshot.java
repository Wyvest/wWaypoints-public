package com.wwaypoints.client.label.preset;

import com.google.gson.*;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.label.CustomIconFiles;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;

/** Bounded immutable transport snapshot; remote identities never become local preset identities. */
public final class SharedPresetSnapshot {
    private static final Gson GSON = new Gson();
    public static final int MAX_BYTES = 64 * 1024;
    private SharedPresetSnapshot() {}

    public static JsonObject capture(LabelPreset preset) {
        if (preset == null || LabelPresetStore.isBlockOnlyPreset(preset)) throw new IllegalArgumentException("Select a label preset.");
        JsonObject data = GSON.toJsonTree(preset).getAsJsonObject();
        for (String key : new String[]{"id", "originPresetId", "createdAtMs", "lastModifiedMs"}) data.remove(key);
        validate(data);
        validateIcon(preset.composition);
        validateIcon(preset.originComposition);
        return data;
    }

    public static LabelPreset preview(JsonObject payload) {
        return readPreset(filenamesOnly(payload));
    }

    public static JsonObject forSend(JsonObject payload) {
        JsonObject data = filenamesOnly(payload);
        readPreset(data);
        return data;
    }

    private static JsonObject filenamesOnly(JsonObject payload) {
        if (payload == null) throw new IllegalArgumentException("Missing preset.");
        JsonObject data = new JsonObject();
        for (var entry : payload.entrySet()) {
            if (!entry.getKey().equals("customIcons")) data.add(entry.getKey(), entry.getValue());
        }
        validate(data);
        return data.deepCopy();
    }

    private static LabelPreset readPreset(JsonObject payload) {
        LabelPreset preset = GSON.fromJson(payload, LabelPreset.class);
        if (preset == null || preset.composition == null || preset.name == null || preset.name.isBlank()
            || preset.name.length() > 128 || preset.blockOnly || preset.formatVersion != 1
            || preset.composition.schemaVersion != 1) throw new IllegalArgumentException("Invalid shared preset.");
        validateIcon(preset.composition);
        validateIcon(preset.originComposition);
        LabelCompositions.migrate(preset.composition);
        if (preset.originComposition != null) LabelCompositions.migrate(preset.originComposition);
        preset.id = null;
        preset.originPresetId = null;
        return preset;
    }

    private static void validateIcon(LabelComposition composition) {
        if (composition == null || composition.icon == null) return;
        var icon = composition.icon;
        if (icon.source == IconElement.Source.CUSTOM && icon.customIconFile != null && !icon.customIconFile.isEmpty()
            && !CustomIconFiles.isLocalImageFilename(icon.customIconFile)) {
            throw new IllegalArgumentException("Custom image must be a filename in Custom Icons.");
        }
    }

    public static synchronized LabelPreset install(JsonObject payload, String account, String delivery) throws Exception {
        JsonObject snapshot = filenamesOnly(payload);
        LabelPreset source = readPreset(snapshot);
        String receiptId = UUID.nameUUIDFromBytes(("preset-delivery:" + account + ":" + delivery).getBytes(StandardCharsets.UTF_8)).toString();
        LabelPreset received = LabelPresetStore.findById(receiptId);
        if (received != null) { LabelPresetStore.save(); return requireSaved(received); }
        // Identical local content can satisfy acceptance without changing that preset or its ID.
        for (LabelPreset local : LabelPresetStore.myPresets()) {
            if (LabelPresetStore.isBlockOnlyPreset(local) || !source.name.equals(local.name)) continue;
            try { if (capture(local).equals(snapshot)) return requireSaved(local); }
            catch (IllegalArgumentException unsupportedLocal) { /* Invalid local presets do not block receipt. */ }
        }
        received = LabelPresetStore.importSharedPreset(receiptId, source);
        return requireSaved(received);
    }

    private static LabelPreset requireSaved(LabelPreset preset) throws Exception {
        JsonObject disk = JsonParser.parseString(Files.readString(ModPaths.configDir().resolve("wwaypoints_label_presets.json"))).getAsJsonObject();
        if (disk.has("myPresets")) for (JsonElement item : disk.getAsJsonArray("myPresets")) {
            if (item.isJsonObject() && item.getAsJsonObject().has("id")
                && preset.id.equals(item.getAsJsonObject().get("id").getAsString())) return preset;
        }
        throw new java.io.IOException("Preset could not be saved. The request remains available; free disk space and retry.");
    }

    public static void validate(JsonObject payload) {
        if (payload == null) throw new IllegalArgumentException("Missing preset.");
        bounded(payload, 0, new int[]{0});
        if (payload.toString().getBytes(StandardCharsets.UTF_8).length > MAX_BYTES)
            throw new IllegalArgumentException("Preset is too large (64 KiB maximum).");
    }
    private static void bounded(JsonElement value, int depth, int[] nodes) {
        if (depth > 16 || ++nodes[0] > 4096) throw new IllegalArgumentException("Preset is too complex.");
        if (value.isJsonObject()) for (var entry : value.getAsJsonObject().entrySet()) bounded(entry.getValue(), depth + 1, nodes);
        else if (value.isJsonArray()) {
            if (value.getAsJsonArray().size() > 64) throw new IllegalArgumentException("Preset array is too large.");
            for (JsonElement element : value.getAsJsonArray()) bounded(element, depth + 1, nodes);
        } else if (value.isJsonPrimitive()) {
            var primitive = value.getAsJsonPrimitive();
            if (primitive.isNumber() && (!Double.isFinite(primitive.getAsDouble()) || Math.abs(primitive.getAsDouble()) > 100000000))
                throw new IllegalArgumentException("Preset contains an invalid number.");
            if (primitive.isString() && primitive.getAsString().length() > 1024) throw new IllegalArgumentException("Preset text is too long.");
        }
    }
}
