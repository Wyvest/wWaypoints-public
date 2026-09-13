package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Durable-folder limits; never applied to local copies, one-time sends or Party Folders. */
public final class SharedFolderItemLimits {
	public static final int MAX_ITEMS = 100;
	public static final String SUMMARY = "Limit: 100 items, including the root folder and groups.";
	public static final String HELP = "100 items including the root, subfolders and groups. Clumps count as one. Existing larger folders can shrink without losing their contents.";
	public static final String ERROR = "Shared folders allow 100 items, including folders and groups. Remove items to share or sync; your local copy is kept.";
	private final Map<String, Integer> remoteCounts = new HashMap<>();
	private final Set<String> notified = new HashSet<>();

	public static int count(JsonObject snapshot) {
		return snapshot != null && snapshot.has("items") && snapshot.get("items").isJsonArray()
			? snapshot.getAsJsonArray("items").size() : 0;
	}

	public static boolean canCreate(int count) { return count > 0 && count <= MAX_ITEMS; }

	public static boolean canUpdate(int previousCount, int nextCount) {
		return canCreate(nextCount) || nextCount > MAX_ITEMS && nextCount < previousCount;
	}

	void observe(String id, JsonObject snapshot) { remoteCounts.put(id, count(snapshot)); }

	boolean canPublish(String id, JsonObject snapshot) {
		return canUpdate(remoteCounts.getOrDefault(id, 0), count(snapshot));
	}

	boolean firstRejection(String id) { return notified.add(id); }
	void accepted(String id, JsonObject snapshot) { observe(id, snapshot); notified.remove(id); }
	void clear() { remoteCounts.clear(); notified.clear(); }
	void retain(Set<String> ids) { remoteCounts.keySet().retainAll(ids); notified.retainAll(ids); }
}
