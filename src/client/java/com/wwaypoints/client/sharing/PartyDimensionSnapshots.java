package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointSharingCodec;

import java.util.HashMap;
import java.util.Map;

/** Keeps Party Folder waypoint trees separate while the party moves between dimensions. */
final class PartyDimensionSnapshots {
	private final Map<String, View> byDimension = new HashMap<>();

	void clear() {
		byDimension.clear();
	}

	void remember(String dimension, JsonObject payload) {
		if (dimension == null || dimension.isBlank() || payload == null) return;
		remember(dimension, payload, 0L, 0L, "", null);
	}

	JsonObject restore(String dimension, JsonObject template) {
		return restoreView(dimension, template).payload();
	}

	void remember(String dimension, JsonObject payload, long epoch, long revision, String hash, PartyEditRebase.Checkpoint edits) {
		if (dimension == null || dimension.isBlank() || payload == null) return;
		byDimension.put(dimension, new View(payload.deepCopy(), epoch, revision, hash, edits));
	}

	View restoreView(String dimension, JsonObject template) {
		View remembered = dimension == null ? null : byDimension.get(dimension);
		return remembered == null ? new View(folderShell(template), 0L, 0L, "", null)
			: new View(remembered.payload().deepCopy(), remembered.contextEpoch(), remembered.revision(), remembered.hash(), remembered.edits());
	}

	/** The dimensions holding edits to {@code partyId} that the backend has not acknowledged. */
	Map<String, View> unsent(String partyId) {
		Map<String, View> result = new HashMap<>();
		byDimension.forEach((dimension, view) -> {
			if (view.edits() != null && view.edits().partyId().equals(partyId)
				&& !WaypointSharingCodec.hash(view.payload()).equals(view.hash())) result.put(dimension, view);
		});
		return result;
	}

	void put(String dimension, View view) { byDimension.put(dimension, view); }

	record View(JsonObject payload, long contextEpoch, long revision, String hash, PartyEditRebase.Checkpoint edits) { }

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
