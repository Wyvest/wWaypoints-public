package com.wwaypoints.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Adapts the version 10 dimension schema into the stable in-memory waypoint model. */
public final class WaypointStorageV10Reader {
	private WaypointStorageV10Reader() {
	}

	static WaypointStorage.LoadResult loadV10(JsonObject rootObj) {
		List<Waypoint> waypoints = new ArrayList<>();
		Map<String, ClumpData> clumpsById = new HashMap<>();
		Map<String, GroupData> groupsById = new HashMap<>();
		Map<String, FolderData> foldersById = new HashMap<>();
		Set<String> foldedGroupIds = new HashSet<>();
		Set<String> foldedFolderIds = new HashSet<>();
		List<WaypointMenuNavigation.Entry> navStack = new ArrayList<>();

		JsonObject ui = rootObj.has("uiState") && rootObj.get("uiState").isJsonObject() ? rootObj.getAsJsonObject("uiState") : null;
		if (ui != null) {
			JsonObject collapsed = ui.has("collapsed") && ui.get("collapsed").isJsonObject() ? ui.getAsJsonObject("collapsed") : null;
			if (collapsed == null) {
				collapsed = ui.has("expanded") && ui.get("expanded").isJsonObject() ? ui.getAsJsonObject("expanded") : null;
			}
			if (collapsed != null) {
				readCollapsedIds(collapsed, "groups", foldedGroupIds);
				readCollapsedIds(collapsed, "folders", foldedFolderIds);
			}
			if (ui.has("navStack") && ui.get("navStack").isJsonArray()) {
				for (JsonElement el : ui.getAsJsonArray("navStack")) {
					if (!el.isJsonObject()) continue;
					JsonObject obj = el.getAsJsonObject();
					String typeRaw = obj.has("type") ? obj.get("type").getAsString() : null;
					String id = obj.has("id") ? obj.get("id").getAsString() : null;
					if (typeRaw == null || id == null || id.isBlank()) continue;
					try {
						WaypointMenuNavigation.ScopeType type = switch (typeRaw.trim().toLowerCase(java.util.Locale.ROOT)) {
							case "folder" -> WaypointMenuNavigation.ScopeType.FOLDER;
							case "group" -> WaypointMenuNavigation.ScopeType.GROUP;
							default -> WaypointMenuNavigation.ScopeType.valueOf(typeRaw.trim().toUpperCase());
						};
						if (type != WaypointMenuNavigation.ScopeType.ROOT) {
							navStack.add(new WaypointMenuNavigation.Entry(type, id));
						}
					} catch (Exception ignored) {
					}
				}
			}
		}

		JsonArray allItems = expandedItems(rootObj, false);
		Set<String> seenIds = new HashSet<>();
		for (JsonElement el : allItems) {
			if (!el.isJsonObject()) continue;
			JsonObject item = el.getAsJsonObject();
			String id = item.has("id") ? item.get("id").getAsString() : UUID.randomUUID().toString();
			if (!seenIds.add(id)) throw new IllegalArgumentException("Duplicate waypoint ID");
			JsonObject legacy = v10ItemToLegacyWaypointJson(item);
			WaypointStorage.readWaypointInto(id, legacy, waypoints, clumpsById, groupsById, foldersById, false);
		}
		WaypointStorage.repairBuiltInPresetReferences(waypoints);
		if (!clumpsById.isEmpty()) rememberLoadedClumps(rootObj, waypoints, clumpsById);
		return new WaypointStorage.LoadResult(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, navStack);
	}

	private static void rememberLoadedClumps(JsonObject root, List<Waypoint> waypoints, Map<String, ClumpData> clumps) {
		Map<String, JsonObject> originals = new HashMap<>();
		Set<String> compactIds = new HashSet<>();
		for (JsonElement element : root.getAsJsonArray("items")) {
			if (!element.isJsonObject() || !element.getAsJsonObject().has("id")) continue;
			JsonObject item = element.getAsJsonObject();
			String id = item.get("id").getAsString();
			if (!clumps.containsKey(id)) continue;
			originals.put(id, item);
			if (item.has("cuboids")) compactIds.add(id);
		}
		if (root.has("v11Clumps")) {
			for (JsonElement element : root.getAsJsonArray("v11Clumps")) {
				JsonObject item = element.getAsJsonObject();
				String id = item.get("id").getAsString();
				originals.put(id, item);
				compactIds.add(id);
			}
		}
		for (Waypoint waypoint : waypoints) {
			String id = waypoint.getId();
			ClumpData clump = clumps.get(id);
			if (clump != null) WaypointStorageSerializer.rememberLoaded(waypoint, clump, originals.get(id), compactIds.contains(id));
		}
	}

	/** The public projection is detached so callers can edit any nested item. */
	public static JsonArray expandedItems(JsonObject rootObj) {
		return expandedItems(rootObj, true);
	}

	private static JsonArray expandedItems(JsonObject rootObj, boolean detached) {
		JsonArray items = rootObj.getAsJsonArray("items");
		JsonArray allItems = new JsonArray(items.size());
		for (JsonElement element : items) {
			if (!element.isJsonObject() || !element.getAsJsonObject().has("cuboids")) {
				// The internal conversion only reads ordinary items. Retained clump baselines are copied separately.
				allItems.add(detached ? element.deepCopy() : element);
				continue;
			}
			JsonObject item = element.getAsJsonObject().deepCopy();
			if (rootObj.get("format").getAsInt() != 11 || !"clump".equals(item.get("type").getAsString()) || (!detached && !item.has("id")))
				throw new IllegalArgumentException("Invalid inline cuboid item");
			item.add("blocks", ClumpCuboidCodec.decode(item));
			item.remove("cuboids");
			allItems.add(item);
		}
		Set<String> compactIds = new HashSet<>();
		if (rootObj.has("v11Clumps")) {
			if (!rootObj.has("format") || rootObj.get("format").getAsInt() != 11
				|| !rootObj.get("v11Clumps").isJsonArray()) throw new IllegalArgumentException("Invalid v11 clumps");
			for (JsonElement element : rootObj.getAsJsonArray("v11Clumps")) {
				JsonObject item = element.getAsJsonObject().deepCopy();
				if (!"clump".equals(item.get("type").getAsString())
					|| !compactIds.add(item.get("id").getAsString())) throw new IllegalArgumentException("Invalid v11 clump identity");
				item.add("blocks", ClumpCuboidCodec.decode(item));
				allItems.add(item);
			}
		}
		if (rootObj.has("itemOrder") && rootObj.get("itemOrder").isJsonArray()) {
			Map<String, Integer> order = new HashMap<>();
			for (JsonElement id : rootObj.getAsJsonArray("itemOrder")) order.putIfAbsent(id.getAsString(), order.size());
			List<JsonElement> sorted = new ArrayList<>();
			allItems.forEach(sorted::add);
			sorted.sort(java.util.Comparator.comparingInt(item -> item.isJsonObject() && item.getAsJsonObject().has("id")
				? order.getOrDefault(item.getAsJsonObject().get("id").getAsString(), Integer.MAX_VALUE) : Integer.MAX_VALUE));
			allItems = new JsonArray();
			for (JsonElement item : sorted) allItems.add(item);
		}
		return allItems;
	}

	public static JsonObject toLegacyItem(JsonObject item) {
		if (item == null) return null;
		JsonObject legacy = v10ItemToLegacyWaypointJson(item);
		if (item.has("id")) legacy.add("id", item.get("id"));
		return legacy;
	}

	private static void readCollapsedIds(JsonObject collapsed, String key, Set<String> out) {
		if (!collapsed.has(key) || !collapsed.get(key).isJsonArray()) return;
		for (JsonElement el : collapsed.getAsJsonArray(key)) {
			if (!el.isJsonPrimitive()) continue;
			String id = el.getAsString();
			if (id != null && !id.isBlank()) {
				out.add(id);
			}
		}
	}

	private static JsonObject v10ItemToLegacyWaypointJson(JsonObject item) {
		JsonObject obj = new JsonObject();
		String typeRaw = item.has("type") ? item.get("type").getAsString() : "waypoint";
		String type = switch (typeRaw.trim().toLowerCase(java.util.Locale.ROOT)) {
			case "clump" -> "CLUMP";
			case "group" -> "GROUP";
			case "folder" -> "FOLDER";
			default -> "NORMAL";
		};
		obj.addProperty("type", type);
		if (item.has("name")) obj.add("name", item.get("name"));
		JsonArray pos = item.has("pos") && item.get("pos").isJsonArray() ? item.getAsJsonArray("pos") : null;
		obj.addProperty("x", intAt(pos, 0, 0));
		obj.addProperty("y", intAt(pos, 1, 0));
		obj.addProperty("z", intAt(pos, 2, 0));
		JsonObject color = item.has("color") && item.get("color").isJsonObject() ? item.getAsJsonObject("color") : null;
		if (color != null) {
			if (color.has("h")) obj.add("h", color.get("h"));
			if (color.has("s")) obj.add("s", color.get("s"));
			if (color.has("v")) obj.add("v", color.get("v"));
		}
		if (item.has("icon")) obj.add("iconId", item.get("icon"));
		JsonObject display = item.has("display") && item.get("display").isJsonObject() ? item.getAsJsonObject("display") : null;
		if (display != null) {
			if (display.has("mode")) obj.addProperty("displayMode", display.get("mode").getAsString().toUpperCase(java.util.Locale.ROOT));
			if (display.has("hidden")) obj.add("hidden", display.get("hidden"));
			if (display.has("locked")) obj.add("locked", display.get("locked"));
		}
		JsonObject props = item.has("properties") && item.get("properties").isJsonObject() ? item.getAsJsonObject("properties") : null;
		if (props != null) {
			copyIfPresent(props, obj, "autoSupplyDrop");
			copyIfPresent(props, obj, "autoPickWaypoint");
			copyIfPresent(props, obj, "deathWaypoint");
			copyIfPresent(props, obj, "deleteOnArrival");
			copyIfPresent(props, obj, "outlineOpacity");
			copyIfPresent(props, obj, "fillOpacity");
			copyIfPresent(props, obj, "outlineThickness");
			copyIfPresent(props, obj, "iconScale");
			copyIfPresent(props, obj, "showDistance");
			copyIfPresent(props, obj, "renderThroughWalls");
			copyIfPresent(props, obj, "labelFadeStart");
			copyIfPresent(props, obj, "labelFadeEnd");
			copyIfPresent(props, obj, "collapseDistance"); copyIfPresent(props, obj, "folderKeybind");
			copyIfPresent(props, obj, "dynamicY"); copyIfPresent(props, obj, "dynamicYOffset");
		}
		JsonObject label = item.has("label") && item.get("label").isJsonObject() ? item.getAsJsonObject("label") : null;
		if (label != null) {
			if (label.has("preset") && !label.get("preset").isJsonNull()) obj.add("sourcePresetId", label.get("preset"));
			if (label.has("pendingBlockIconResolution")) obj.add("pendingBlockIconResolution", label.get("pendingBlockIconResolution"));
			JsonObject custom = label.has("customizations") && label.get("customizations").isJsonObject() ? label.getAsJsonObject("customizations") : null;
			if (custom != null) {
				if (custom.has("composition")) obj.add("labelComposition", custom.get("composition"));
				if (custom.has("globals")) obj.add("labelGlobals", custom.get("globals"));
			}
		}
		if (item.has("blockModelShape")) {
			obj.add("blockModelShape", item.get("blockModelShape"));
		}
		if ("CLUMP".equals(type) && item.has("blocks") && item.get("blocks").isJsonArray()) {
			JsonArray members = new JsonArray();
			for (JsonElement blockEl : item.getAsJsonArray("blocks")) {
				if (blockEl.isJsonArray()) {
					JsonArray block = blockEl.getAsJsonArray();
					JsonObject member = new JsonObject();
					member.addProperty("x", intAt(block, 0, 0));
					member.addProperty("y", intAt(block, 1, 0));
					member.addProperty("z", intAt(block, 2, 0));
					members.add(member);
				} else if (blockEl.isJsonObject()) {
					JsonObject block = blockEl.getAsJsonObject();
					JsonObject member = new JsonObject();
					JsonArray blockPos = block.has("pos") && block.get("pos").isJsonArray() ? block.getAsJsonArray("pos") : null;
					member.addProperty("x", intAt(blockPos, 0, block.has("x") ? block.get("x").getAsInt() : 0));
					member.addProperty("y", intAt(blockPos, 1, block.has("y") ? block.get("y").getAsInt() : 0));
					member.addProperty("z", intAt(blockPos, 2, block.has("z") ? block.get("z").getAsInt() : 0));
					if (block.has("name")) member.add("name", block.get("name"));
					if (block.has("color")) member.add("color", block.get("color"));
					if (block.has("icon")) member.add("iconId", block.get("icon"));
					else if (block.has("iconId")) member.add("iconId", block.get("iconId"));
					if (block.has("blockModelShape")) member.add("blockModelShape", block.get("blockModelShape"));
					members.add(member);
				}
			}
			obj.add("members", members);
			if (item.has("open")) obj.add("open", item.get("open"));
		}
		if (("GROUP".equals(type) || "FOLDER".equals(type)) && item.has("members") && item.get("members").isJsonArray()) {
			obj.add("GROUP".equals(type) ? "groupMembers" : "folderMembers", item.get("members"));
		}
		return obj;
	}

	private static int intAt(JsonArray array, int idx, int fallback) {
		try {
			return array != null && idx >= 0 && idx < array.size() ? array.get(idx).getAsInt() : fallback;
		} catch (Exception ignored) {
			return fallback;
		}
	}

	private static void copyIfPresent(JsonObject from, JsonObject to, String key) {
		if (from.has(key)) {
			to.add(key, from.get(key));
		}
	}

}
