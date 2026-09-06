package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.Map;

/** Keeps Party Folder waypoint trees separate while the party moves between dimensions. */
final class PartyDimensionSnapshots {
	private final Map<String, JsonObject> byDimension = new HashMap<>();

	void clear() {
		byDimension.clear();
	}

	void remember(String dimension, JsonObject payload) {
		if (dimension == null || dimension.isBlank() || payload == null) return;
		byDimension.put(dimension, payload.deepCopy());
	}

	JsonObject restore(String dimension, JsonObject template) {
		JsonObject remembered = dimension == null ? null : byDimension.get(dimension);
		return remembered != null ? remembered.deepCopy() : folderShell(template);
	}

	static JsonObject folderShell(JsonObject payload) {
		if (payload == null) return null;
		JsonObject shell = payload.deepCopy();
		JsonArray items = payload.getAsJsonArray("items");
		JsonArray shellItems = new JsonArray();
		if (items != null) for (JsonElement element : items) {
			if (!element.isJsonObject()) continue;
			JsonObject item = element.getAsJsonObject();
			if (!item.has("type") || !"folder".equals(item.get("type").getAsString())) continue;
			JsonObject folder = item.deepCopy();
			folder.add("members", new JsonArray());
			shellItems.add(folder);
			break;
		}
		shell.add("items", shellItems);
		return shellItems.isEmpty() ? null : shell;
	}
}
