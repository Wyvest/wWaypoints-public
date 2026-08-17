package com.wwaypoints.client.label.preset;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.AtomicJsonFile;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.List;

/** Reads and writes the stable label-preset JSON envelope. */
final class LabelPresetJsonCodec {
	private LabelPresetJsonCodec() {
	}

	static void read(JsonObject object, Gson gson, List<LabelPreset> presets, int currentFormatVersion, Logger logger) {
		int version = object.has("formatVersion") ? object.get("formatVersion").getAsInt() : currentFormatVersion;
		if (version > currentFormatVersion) {
			logger.warn("Label presets file is from a newer format version ({}); attempting best-effort load.", version);
		}
		if (!object.has("myPresets") || !object.get("myPresets").isJsonArray()) return;
		JsonArray array = object.getAsJsonArray("myPresets");
		for (JsonElement element : array) {
			if (!element.isJsonObject()) continue;
			try {
				LabelPreset preset = gson.fromJson(element, LabelPreset.class);
				if (preset != null && preset.id != null && !preset.id.isBlank()) presets.add(preset);
			} catch (Exception ignored) {
			}
		}
	}

	static void write(Path path, Gson gson, List<LabelPreset> presets, int formatVersion, Logger logger) {
		JsonObject root = new JsonObject();
		root.addProperty("formatVersion", formatVersion);
		root.add("myPresets", gson.toJsonTree(presets));
		AtomicJsonFile.write(path, gson, root, logger, "label presets");
	}
}
