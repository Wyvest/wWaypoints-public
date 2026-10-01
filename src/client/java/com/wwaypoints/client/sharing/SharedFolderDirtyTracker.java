package com.wwaypoints.client.sharing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Compares immutable persistence items, avoiding a second encoding of unchanged shared trees. */
final class SharedFolderDirtyTracker {
	private final Map<String, Map<String, JsonElement>> previous = new HashMap<>();
	private final Set<String> dirty = new HashSet<>();
	private final Set<String> settled = new HashSet<>();
	private JsonElement appearance;

	void clear() { previous.clear(); dirty.clear(); settled.clear(); appearance = null; }
	void unknown() { dirty.addAll(previous.keySet()); previous.clear(); settled.clear(); }
	void changed(String root) { dirty.add(root); }
	boolean pending(String root) { return dirty.contains(root) || !previous.containsKey(root) && !settled.contains(root); }
	void consumed(String root) { dirty.remove(root); settled.add(root); }

	void observe(JsonObject saved, Set<String> roots, JsonElement appearance) {
		Map<String, JsonElement> items = new HashMap<>();
		for (String key : new String[]{"items", "v11Clumps"}) {
			if (!saved.has(key)) continue;
			for (JsonElement value : saved.getAsJsonArray(key)) {
				if (value.isJsonObject() && value.getAsJsonObject().has("id"))
					items.put(value.getAsJsonObject().get("id").getAsString(), value);
			}
		}
		boolean appearanceChanged = !java.util.Objects.equals(this.appearance, appearance);
		this.appearance = appearance;
		for (String root : roots) {
			Map<String, JsonElement> tree = descendants(root, items);
			if (appearanceChanged || !tree.equals(previous.get(root))) dirty.add(root);
			previous.put(root, tree);
		}
		previous.keySet().retainAll(roots);
		dirty.retainAll(roots);
		settled.retainAll(roots);
	}

	private static Map<String, JsonElement> descendants(String root, Map<String, JsonElement> items) {
		Map<String, JsonElement> tree = new HashMap<>();
		Set<String> seen = new HashSet<>();
		ArrayDeque<String> queue = new ArrayDeque<>();
		queue.add(root);
		while (!queue.isEmpty()) {
			String id = queue.removeFirst();
			if (!seen.add(id)) continue;
			JsonElement item = items.get(id);
			if (item == null) continue;
			tree.put(id, item);
			JsonObject object = item.getAsJsonObject();
			if (object.has("members")) for (JsonElement member : object.getAsJsonArray("members")) queue.add(member.getAsString());
		}
		return tree;
	}
}
