package com.wwaypoints.client.screen;

import com.google.gson.*;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.WaypointStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/** Serialization, migration, and storage operations for import/export. */
final class ImportExportDataService {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FORMAT_ID = "wwaypoints";
	private static final int FORMAT_VERSION = 1;

	static String defaultExportFileName(ExportTarget target) {
		Minecraft mc = Minecraft.getInstance();
		String location;
		if (target != null && target.isAllWorlds()) {
			location = "All worlds";
		} else {
			location = currentWorldOrServerName(mc);
		}
		if (location == null || location.isBlank()) {
			location = "wWaypoints";
		}

		String base = sanitizeFileBase(location);
		if (base.isBlank()) {
			base = "wWaypoints";
		}
		return base + ".wwaypoint";
	}

	static String currentWorldOrServerName(Minecraft mc) {
		String raw = null;
		try {
			if (mc != null && mc.getCurrentServer() != null) {
				raw = mc.getCurrentServer().name;
			} else if (mc != null && mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getWorldData() != null) {
				raw = mc.getSingleplayerServer().getWorldData().getLevelName();
			}
		} catch (Exception ignored) {
		}
		if (raw == null || raw.isBlank()) {
			raw = "World";
		}
		return raw;
	}

	static String currentWorldOrServerLabel(Minecraft mc) {
		String name = currentWorldOrServerName(mc);
		if (name == null || name.isBlank()) {
			return "Current World (World)";
		}
		boolean isServer = false;
		try {
			isServer = mc != null && mc.getCurrentServer() != null;
		} catch (Exception ignored) {
		}
		String prefix = isServer ? "Current Server" : "Current World";
		return prefix + " (" + name + ")";
	}

	static String sanitizeFileBase(String raw) {
		if (raw == null) {
			return "";
		}
		String safe = stripMinecraftFormatting(raw)
			.replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]", "_")
			.replaceAll("\\s+", " ")
			.trim();
		while (safe.endsWith(" ") || safe.endsWith(".")) {
			safe = safe.substring(0, safe.length() - 1);
		}
		if (safe.length() > 120) {
			safe = safe.substring(0, 120).trim();
		}
		return safe;
	}

	static String stripMinecraftFormatting(String raw) {
		if (raw == null || raw.isEmpty()) {
			return raw;
		}
		StringBuilder sb = new StringBuilder(raw.length());
		for (int i = 0; i < raw.length(); i++) {
			char c = raw.charAt(i);
			if (c == '\u00A7') {
				if (i + 1 < raw.length()) {
					i++;
				}
				continue;
			}
			sb.append(c);
		}
		return sb.toString();
	}

	static JsonObject parseImportRoot(String json) {
		JsonElement rootEl;
		try {
			rootEl = GSON.fromJson(json, JsonElement.class);
		} catch (Exception e) {
			return null;
		}
		if (rootEl == null || !rootEl.isJsonObject()) {
			return null;
		}
		JsonObject root = rootEl.getAsJsonObject();
		if (!root.has("format") || !FORMAT_ID.equalsIgnoreCase(root.get("format").getAsString())) {
			return null;
		}
		int ver = 1;
		if (root.has("formatVersion")) {
			try {
				ver = root.get("formatVersion").getAsInt();
			} catch (Exception e) {
				return null;
			}
		}
		if (ver < 1 || ver > FORMAT_VERSION) {
			return null;
		}
		if (!root.has("worlds") || !root.get("worlds").isJsonArray()) {
			return null;
		}
		return root;
	}

	static List<JsonObject> listImportWorlds(JsonObject root) {
		List<JsonObject> out = new ArrayList<>();
		if (root == null || !root.has("worlds") || !root.get("worlds").isJsonArray()) {
			return out;
		}
		JsonArray worlds = root.getAsJsonArray("worlds");
		for (JsonElement wEl : worlds) {
			if (!wEl.isJsonObject()) continue;
			JsonObject w = wEl.getAsJsonObject();
			if (!w.has("dimensions") || !w.get("dimensions").isJsonObject()) continue;
			out.add(w);
		}
		return out;
	}

	static boolean applyImportMultipleWorldsAsStored(JsonObject root) {
		if (root == null || !root.has("worlds") || !root.get("worlds").isJsonArray()) {
			return false;
		}
		String currentWorldId = WaypointsClient.getCurrentWorldId();
		boolean touchedCurrent = false;
		JsonArray worlds = root.getAsJsonArray("worlds");
		for (JsonElement wEl : worlds) {
			if (!wEl.isJsonObject()) continue;
			JsonObject w = wEl.getAsJsonObject();
			String worldId = w.has("worldId") ? w.get("worldId").getAsString() : null;
			if (worldId == null || worldId.isBlank()) continue;
			worldId = worldId.replaceAll("[^a-zA-Z0-9_.-]", "_");
			if (!w.has("dimensions") || !w.get("dimensions").isJsonObject()) continue;
			JsonObject dims = w.getAsJsonObject("dimensions");
			for (String rawDimId : dimensionIds(dims)) {
				String dimId = canonicalizeDimensionId(rawDimId);
				JsonElement dimEl = dims.get(rawDimId);
				JsonObject normalized = normalizeDimensionJson(dimEl);
				Path path = WaypointStorage.getPathForDimensionId(worldId, dimId);
				try {
					Files.createDirectories(path.getParent());
					backupIfExists(path);
					Files.writeString(path, GSON.toJson(normalized));
				} catch (Exception ignored) {
				}
			}
			if (currentWorldId != null && currentWorldId.equals(worldId)) {
				touchedCurrent = true;
			}
		}
		if (touchedCurrent) {
			try {
				WaypointsClient.reloadActiveDimensionWaypoints();
				WaypointsClient.saveWaypoints();
			} catch (Exception ignored) {
			}
		}
		return true;
	}

	static int applyImportSingleWorldOverrideCurrent(JsonObject world) {
		String currentWorldId = WaypointsClient.getCurrentWorldId();
		if (currentWorldId == null || currentWorldId.isBlank() || world == null) {
			return -1;
		}
		if (!world.has("dimensions") || !world.get("dimensions").isJsonObject()) {
			return -1;
		}
		JsonObject dims = world.getAsJsonObject("dimensions");
		int imported = 0;
		for (String rawDimId : dimensionIds(dims)) {
			String dimId = canonicalizeDimensionId(rawDimId);
			JsonElement dimEl = dims.get(rawDimId);
			JsonObject normalized = normalizeDimensionJson(dimEl);
			if (normalized.has("waypoints") && normalized.get("waypoints").isJsonArray()) {
				imported += normalized.getAsJsonArray("waypoints").size();
			}
			Path path = WaypointStorage.getPathForDimensionId(currentWorldId, dimId);
			try {
				Files.createDirectories(path.getParent());
				backupIfExists(path);
				Files.writeString(path, GSON.toJson(normalized));
			} catch (Exception ignored) {
			}
		}
		try {
			WaypointsClient.reloadActiveDimensionWaypoints();
			WaypointsClient.saveWaypoints();
		} catch (Exception ignored) {
		}
		return imported;
	}

	static boolean hasAnyOverlapsWithCurrentWorld(JsonObject dims, String currentWorldId) {
		if (dims == null || currentWorldId == null || currentWorldId.isBlank()) {
			return false;
		}
		for (String rawDimId : dimensionIds(dims)) {
			String dimId = canonicalizeDimensionId(rawDimId);
			JsonElement dimEl = dims.get(rawDimId);
			JsonObject imported = normalizeDimensionJson(dimEl);
			Set<Long> importedOcc = collectOccupiedPositions(imported);
			if (importedOcc.isEmpty()) {
				continue;
			}
			JsonObject existing = readExistingDimensionJson(currentWorldId, dimId);
			Set<Long> existingOcc = collectOccupiedPositions(existing);
			for (Long pos : importedOcc) {
				if (existingOcc.contains(pos)) {
					return true;
				}
			}
		}
		return false;
	}

	static int applyImportSingleWorldAddToCurrent(JsonObject world, MergeConflictPolicy policy) {
		String currentWorldId = WaypointsClient.getCurrentWorldId();
		if (currentWorldId == null || currentWorldId.isBlank() || world == null) {
			return -1;
		}
		if (!world.has("dimensions") || !world.get("dimensions").isJsonObject()) {
			return -1;
		}
		JsonObject dims = world.getAsJsonObject("dimensions");
		int importedCount = 0;

		for (String rawDimId : dimensionIds(dims)) {
			String dimId = canonicalizeDimensionId(rawDimId);
			JsonObject importedRoot = normalizeDimensionJson(dims.get(rawDimId));
			JsonObject existingRoot = readExistingDimensionJson(currentWorldId, dimId);

			JsonArray existingArr = existingRoot.has("waypoints") && existingRoot.get("waypoints").isJsonArray()
				? existingRoot.getAsJsonArray("waypoints") : new JsonArray();
			JsonArray importedArr = importedRoot.has("waypoints") && importedRoot.get("waypoints").isJsonArray()
				? importedRoot.getAsJsonArray("waypoints") : new JsonArray();

			Set<Long> existingOccupied = collectOccupiedPositions(existingRoot);
			Set<Long> conflictPositions = new HashSet<>();

			List<JsonObject> importedKept = new ArrayList<>();
			java.util.Map<String, String> idRemap = new java.util.HashMap<>();

			for (JsonElement el : importedArr) {
				if (!el.isJsonObject()) continue;
				JsonObject obj = el.getAsJsonObject();
				String type = obj.has("type") ? obj.get("type").getAsString() : "NORMAL";
				boolean isNormal = "NORMAL".equalsIgnoreCase(type) || type.isBlank();
				boolean isClump = "CLUMP".equalsIgnoreCase(type);
				boolean isGroup = "GROUP".equalsIgnoreCase(type);
				if (!isNormal && !isClump && !isGroup) {
					continue;
				}

				boolean conflicts = false;
				if (isNormal || isClump) {
					for (long pos : occupiedPositionsForWaypointObject(obj, isClump)) {
						if (existingOccupied.contains(pos)) {
							conflicts = true;
							conflictPositions.add(pos);
						}
					}
				}
				if (conflicts && policy == MergeConflictPolicy.KEEP_CURRENT) {
					continue;
				}

				String oldId = obj.has("id") ? obj.get("id").getAsString() : UUID.randomUUID().toString();
				String newId = UUID.randomUUID().toString();
				idRemap.put(oldId, newId);

				JsonObject copy = GSON.fromJson(GSON.toJsonTree(obj), JsonObject.class);
				copy.addProperty("id", newId);
				importedKept.add(copy);
			}

			if (policy == MergeConflictPolicy.OVERRIDE_CONFLICTS && !conflictPositions.isEmpty()) {
				JsonArray keptExisting = new JsonArray();
				for (JsonElement el : existingArr) {
					if (!el.isJsonObject()) continue;
					JsonObject obj = el.getAsJsonObject();
					String type = obj.has("type") ? obj.get("type").getAsString() : "NORMAL";
					boolean isNormal = "NORMAL".equalsIgnoreCase(type) || type.isBlank();
					boolean isClump = "CLUMP".equalsIgnoreCase(type);
					if (!isNormal && !isClump) {
						keptExisting.add(el);
						continue;
					}
					boolean remove = false;
					for (long pos : occupiedPositionsForWaypointObject(obj, isClump)) {
						if (conflictPositions.contains(pos)) {
							remove = true;
							break;
						}
					}
					if (!remove) {
						keptExisting.add(el);
					}
				}
				existingRoot.add("waypoints", keptExisting);
				existingArr = keptExisting;
			}

			// Update imported group member references after id remap and filtering.
			Set<String> importedNewIds = new HashSet<>(idRemap.values());
			for (JsonObject obj : importedKept) {
				String type = obj.has("type") ? obj.get("type").getAsString() : "NORMAL";
				if (!"GROUP".equalsIgnoreCase(type)) continue;
				if (!obj.has("groupMembers") || !obj.get("groupMembers").isJsonArray()) continue;
				JsonArray members = obj.getAsJsonArray("groupMembers");
				JsonArray outMembers = new JsonArray();
				for (JsonElement m : members) {
					if (!m.isJsonPrimitive()) continue;
					String old = m.getAsString();
					String mapped = idRemap.get(old);
					if (mapped != null && importedNewIds.contains(mapped)) {
						outMembers.add(mapped);
					}
				}
				obj.add("groupMembers", outMembers);
			}

			JsonArray merged = new JsonArray();
			for (JsonElement el : existingArr) {
				merged.add(el);
			}
			for (JsonObject obj : importedKept) {
				merged.add(obj);
			}
			existingRoot.add("waypoints", merged);
			importedCount += importedKept.size();

			cleanupGroupMembers(existingRoot);

			Path out = WaypointStorage.getPathForDimensionId(currentWorldId, dimId);
			try {
				Files.createDirectories(out.getParent());
				backupIfExists(out);
				Files.writeString(out, GSON.toJson(existingRoot));
			} catch (Exception ignored) {
			}
		}

		try {
			WaypointsClient.reloadActiveDimensionWaypoints();
			WaypointsClient.saveWaypoints();
		} catch (Exception ignored) {
		}

		return importedCount;
	}

	static void cleanupGroupMembers(JsonObject dimensionRoot) {
		if (dimensionRoot == null || !dimensionRoot.has("waypoints") || !dimensionRoot.get("waypoints").isJsonArray()) {
			return;
		}
		JsonArray arr = dimensionRoot.getAsJsonArray("waypoints");
		Set<String> ids = new HashSet<>();
		for (JsonElement el : arr) {
			if (!el.isJsonObject()) continue;
			JsonObject obj = el.getAsJsonObject();
			if (obj.has("id")) {
				ids.add(obj.get("id").getAsString());
			}
		}
		for (JsonElement el : arr) {
			if (!el.isJsonObject()) continue;
			JsonObject obj = el.getAsJsonObject();
			String type = obj.has("type") ? obj.get("type").getAsString() : "NORMAL";
			if (!"GROUP".equalsIgnoreCase(type)) continue;
			if (!obj.has("groupMembers") || !obj.get("groupMembers").isJsonArray()) continue;
			JsonArray members = obj.getAsJsonArray("groupMembers");
			JsonArray out = new JsonArray();
			for (JsonElement m : members) {
				if (!m.isJsonPrimitive()) continue;
				String id = m.getAsString();
				if (ids.contains(id)) {
					out.add(id);
				}
			}
			obj.add("groupMembers", out);
		}
	}

	static JsonObject readExistingDimensionJson(String worldId, WaypointStorage.DimensionKey dimension) {
		return readExistingDimensionJson(worldId, dimension != null ? dimension.id : WaypointStorage.DimensionKey.OVERWORLD.id);
	}

	static JsonObject readExistingDimensionJson(String worldId, String dimensionId) {
		JsonObject empty = new JsonObject();
		empty.addProperty("version", 6);
		empty.add("waypoints", new JsonArray());

		if (worldId == null || worldId.isBlank()) {
			return empty;
		}

		String dimId = dimensionId == null || dimensionId.isBlank() ? WaypointStorage.DimensionKey.OVERWORLD.id : dimensionId;
		WaypointStorage.DimensionKey vanilla = WaypointStorage.DimensionKey.fromId(dimId);
		Path path = WaypointStorage.getPathForDimensionId(worldId, dimId);
		Path legacyWorldDirPath = ModPaths.baseDir().resolve(worldId).resolve(vanilla.fileName);
		Path legacyOverworldPath = ModPaths.baseDir().resolve(worldId + ".json");

		Path chosen = null;
		if (Files.exists(path)) {
			chosen = path;
		} else if (Files.exists(legacyWorldDirPath)) {
			chosen = legacyWorldDirPath;
		} else if (vanilla == WaypointStorage.DimensionKey.OVERWORLD && Files.exists(legacyOverworldPath)) {
			chosen = legacyOverworldPath;
		}
		if (chosen == null) {
			return empty;
		}
		try {
			String raw = Files.readString(chosen);
			JsonElement el = GSON.fromJson(raw, JsonElement.class);
			return normalizeDimensionJson(el);
		} catch (Exception ignored) {
			return empty;
		}
	}

	static void backupIfExists(Path path) {
		try {
			if (path != null && Files.exists(path)) {
				Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
				Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
			}
		} catch (Exception ignored) {
		}
	}

	static JsonObject normalizeDimensionJson(JsonElement dimEl) {
		JsonObject out = new JsonObject();
		out.addProperty("version", 6);
		if (dimEl == null) {
			out.add("waypoints", new JsonArray());
			return out;
		}
		if (dimEl.isJsonArray()) {
			out.add("waypoints", dimEl.getAsJsonArray());
			return out;
		}
		if (!dimEl.isJsonObject()) {
			out.add("waypoints", new JsonArray());
			return out;
		}
		JsonObject obj = dimEl.getAsJsonObject();
		if (obj.has("waypoints") && obj.get("waypoints").isJsonArray()) {
			return obj;
		}
		if (obj.has("items") && obj.get("items").isJsonArray()) {
			JsonArray waypoints = new JsonArray();
			for (JsonElement itemEl : obj.getAsJsonArray("items")) {
				if (!itemEl.isJsonObject()) continue;
				JsonObject converted = v10ItemToLegacyJson(itemEl.getAsJsonObject());
				if (converted != null) {
					waypoints.add(converted);
				}
			}
			out.add("waypoints", waypoints);
			return out;
		}
		out.add("waypoints", new JsonArray());
		return out;
	}

	static JsonObject v10ItemToLegacyJson(JsonObject item) {
		if (item == null) return null;
		JsonObject obj = new JsonObject();
		if (item.has("id")) obj.add("id", item.get("id"));
		if (item.has("name")) obj.add("name", item.get("name"));
		String typeRaw = item.has("type") ? item.get("type").getAsString() : "waypoint";
		String type = switch (typeRaw.toLowerCase(Locale.ROOT)) {
			case "clump" -> "CLUMP";
			case "group" -> "GROUP";
			case "folder" -> "FOLDER";
			default -> "NORMAL";
		};
		obj.addProperty("type", type);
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
			if (display.has("mode")) obj.addProperty("displayMode", display.get("mode").getAsString().toUpperCase(Locale.ROOT));
			if (display.has("hidden")) obj.add("hidden", display.get("hidden"));
			if (display.has("locked")) obj.add("locked", display.get("locked"));
		}
		JsonObject props = item.has("properties") && item.get("properties").isJsonObject() ? item.getAsJsonObject("properties") : null;
		if (props != null) {
			for (String key : List.of("autoSupplyDrop", "autoPickWaypoint", "deathWaypoint", "deleteOnArrival", "outlineOpacity", "fillOpacity", "outlineThickness", "iconScale", "showDistance", "renderThroughWalls", "labelFadeStart", "labelFadeEnd", "collapseDistance")) {
				if (props.has(key)) obj.add(key, props.get(key));
			}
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
		if ("CLUMP".equals(type) && item.has("blocks") && item.get("blocks").isJsonArray()) {
			JsonArray members = new JsonArray();
			for (JsonElement blockEl : item.getAsJsonArray("blocks")) {
				if (!blockEl.isJsonArray()) continue;
				JsonArray block = blockEl.getAsJsonArray();
				JsonObject member = new JsonObject();
				member.addProperty("x", intAt(block, 0, 0));
				member.addProperty("y", intAt(block, 1, 0));
				member.addProperty("z", intAt(block, 2, 0));
				members.add(member);
			}
			obj.add("members", members);
			if (item.has("open")) obj.add("open", item.get("open"));
		}
		if (("GROUP".equals(type) || "FOLDER".equals(type)) && item.has("members") && item.get("members").isJsonArray()) {
			obj.add("GROUP".equals(type) ? "groupMembers" : "folderMembers", item.get("members"));
		}
		return obj;
	}

	static int intAt(JsonArray array, int idx, int fallback) {
		try {
			return array != null && idx >= 0 && idx < array.size() ? array.get(idx).getAsInt() : fallback;
		} catch (Exception ignored) {
			return fallback;
		}
	}

	static Set<Long> collectOccupiedPositions(JsonObject dimensionRoot) {
		Set<Long> out = new HashSet<>();
		if (dimensionRoot == null) return out;
		if (!dimensionRoot.has("waypoints") || !dimensionRoot.get("waypoints").isJsonArray()) return out;
		JsonArray arr = dimensionRoot.getAsJsonArray("waypoints");
		for (JsonElement el : arr) {
			if (!el.isJsonObject()) continue;
			JsonObject obj = el.getAsJsonObject();
			String type = obj.has("type") ? obj.get("type").getAsString() : "NORMAL";
			boolean isNormal = "NORMAL".equalsIgnoreCase(type) || type.isBlank();
			boolean isClump = "CLUMP".equalsIgnoreCase(type);
			if (!isNormal && !isClump) {
				continue;
			}
			for (long pos : occupiedPositionsForWaypointObject(obj, isClump)) {
				out.add(pos);
			}
		}
		return out;
	}

	static Set<Long> occupiedPositionsForWaypointObject(JsonObject obj, boolean isClump) {
		Set<Long> out = new HashSet<>();
		if (obj == null) return out;
		int x = obj.has("x") ? obj.get("x").getAsInt() : 0;
		int y = obj.has("y") ? obj.get("y").getAsInt() : 0;
		int z = obj.has("z") ? obj.get("z").getAsInt() : 0;
		out.add(BlockPos.asLong(x, y, z));
		if (isClump && obj.has("members") && obj.get("members").isJsonArray()) {
			for (JsonElement mEl : obj.getAsJsonArray("members")) {
				if (!mEl.isJsonObject()) continue;
				JsonObject m = mEl.getAsJsonObject();
				int mx = m.has("x") ? m.get("x").getAsInt() : 0;
				int my = m.has("y") ? m.get("y").getAsInt() : 0;
				int mz = m.has("z") ? m.get("z").getAsInt() : 0;
				out.add(BlockPos.asLong(mx, my, mz));
			}
		}
		return out;
	}

	static String buildExportJson(ExportTarget target) {
		try {
			JsonObject root = new JsonObject();
			root.addProperty("format", FORMAT_ID);
			root.addProperty("formatVersion", FORMAT_VERSION);
			root.addProperty("exportedAt", System.currentTimeMillis());
			root.addProperty("scope", target != null && target.isAllWorlds() ? TargetMode.ALL_WORLDS.name() : TargetMode.CURRENT_WORLD.name());

			JsonArray worlds = new JsonArray();
			if (target != null && target.isAllWorlds()) {
				Path dir = com.wwaypoints.client.ModPaths.worldsDir();
				if (Files.exists(dir)) {
					try (var stream = Files.list(dir)) {
						stream.filter(Files::isDirectory).forEach(worldDir -> {
							String worldId = worldDir.getFileName().toString();
							JsonObject w = exportWorld(worldId);
							if (w != null) {
								worlds.add(w);
							}
						});
					}
				}
				Path worldsRoot = com.wwaypoints.client.ModPaths.worldsRootDir();
				if (Files.exists(worldsRoot)) {
					try (var kindStream = Files.list(worldsRoot)) {
						kindStream.filter(Files::isDirectory).forEach(kindDir -> {
							ModPaths.WorldKind kind = worldKindFromFolder(kindDir.getFileName().toString());
							if (kind == null) return;
							try (var worldStream = Files.list(kindDir)) {
								worldStream.filter(Files::isDirectory).forEach(worldDir -> {
									String worldId = worldDir.getFileName().toString();
									JsonObject w = exportWorld(new WaypointStorage.WorldLocation(kind, worldId), worldId);
									if (w != null) {
										worlds.add(w);
									}
								});
							} catch (Exception ignored) {
							}
						});
					}
				}
			} else {
				String worldId = WaypointsClient.getCurrentWorldId();
				if (worldId == null || worldId.isBlank()) {
					return null;
				}
				JsonObject w = exportWorld(worldId);
				if (w != null) {
					worlds.add(w);
				}
			}
			root.add("worlds", worlds);
			return GSON.toJson(root);
		} catch (Exception e) {
			return null;
		}
	}

	static JsonObject exportWorld(String worldId) {
		WaypointStorage.WorldLocation location = null;
		if (worldId != null && worldId.equals(WaypointsClient.getCurrentWorldId())) {
			location = WaypointStorage.getActiveLocation();
		}
		return exportWorld(location, worldId);
	}

	static JsonObject exportWorld(WaypointStorage.WorldLocation location, String worldId) {
		if (worldId == null || worldId.isBlank()) {
			return null;
		}
		JsonObject w = new JsonObject();
		w.addProperty("worldId", worldId);
		JsonObject dims = new JsonObject();
		for (String dimId : exportDimensionIds(location, worldId)) {
			JsonObject existing = readRawDimensionJson(location, worldId, dimId);
			try {
				if (existing != null && dimensionItemCount(existing) > 0) {
					dims.add(dimId, existing);
				}
			} catch (Exception ignored) {
			}
		}
		w.add("dimensions", dims);
		return w;
	}

	static List<String> exportDimensionIds(String worldId) {
		WaypointStorage.WorldLocation location = null;
		if (worldId != null && worldId.equals(WaypointsClient.getCurrentWorldId())) {
			location = WaypointStorage.getActiveLocation();
		}
		return exportDimensionIds(location, worldId);
	}

	static List<String> exportDimensionIds(WaypointStorage.WorldLocation location, String worldId) {
		java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
		if (worldId != null && worldId.equals(WaypointsClient.getCurrentWorldId())) {
			for (String id : WaypointsClient.getKnownDimensionIds()) {
				out.add(canonicalizeDimensionId(id));
			}
		}
		if (location != null) {
			Path dir = ModPaths.worldDir(location.kind(), location.safeName());
			if (Files.isDirectory(dir)) {
				try (var stream = Files.list(dir)) {
					stream.forEach(path -> {
						String id = dimensionIdFromFileName(path);
						if (id != null) out.add(canonicalizeDimensionId(id));
					});
				} catch (Exception ignored) {
				}
			}
		}
		if (location == null) {
			for (WaypointStorage.DimensionKey key : WaypointStorage.DimensionKey.values()) {
				if (WaypointStorage.hasData(worldId, key)) {
					out.add(key.id);
				}
			}
		}
		Path legacyDir = ModPaths.worldsDir().resolve(worldId);
		if (Files.isDirectory(legacyDir)) {
			try (var stream = Files.list(legacyDir)) {
				stream.forEach(path -> {
					String id = dimensionIdFromFileName(path);
					if (id != null) out.add(canonicalizeDimensionId(id));
				});
			} catch (Exception ignored) {
			}
		}
		return new ArrayList<>(out);
	}

	static List<String> dimensionIds(JsonObject dims) {
		List<String> out = new ArrayList<>();
		if (dims == null) return out;
		for (String key : dims.keySet()) {
			if (key != null && !key.isBlank()) {
				out.add(key);
			}
		}
		return out;
	}

	static String canonicalizeDimensionId(String raw) {
		if (raw == null || raw.isBlank()) {
			return "minecraft:overworld";
		}
		String id = raw.trim().toLowerCase(Locale.ROOT);
		if ("minecraft:the_nether".equals(id) || "minecraft:nether".equals(id) || "minecraft:game_nether".equals(id) || id.endsWith(":game_nether")) {
			return "minecraft:the_nether";
		}
		if ("minecraft:the_end".equals(id) || "minecraft:end".equals(id) || "minecraft:game_end".equals(id) || id.endsWith(":game_end")) {
			return "minecraft:the_end";
		}
		if ("minecraft:overworld".equals(id) || "minecraft:game_world".equals(id) || id.endsWith(":game_world")) {
			return "minecraft:overworld";
		}
		return id;
	}

	static String dimensionIdFromFileName(Path path) {
		if (path == null || !Files.isRegularFile(path)) return null;
		String name = path.getFileName().toString();
		if (!name.endsWith(".json") || name.endsWith(".tmp") || name.endsWith(".bak")) return null;
		String stem = name.substring(0, name.length() - 5);
		if ("minecraft_overworld".equals(stem) || "overworld".equals(stem)) return "minecraft:overworld";
		if ("minecraft_the_nether".equals(stem) || "nether".equals(stem)) return "minecraft:the_nether";
		if ("minecraft_the_end".equals(stem) || "end".equals(stem)) return "minecraft:the_end";
		int split = stem.indexOf('_');
		return canonicalizeDimensionId(split > 0 ? stem.substring(0, split) + ":" + stem.substring(split + 1) : stem);
	}

	static int dimensionItemCount(JsonObject root) {
		if (root == null) return 0;
		if (root.has("items") && root.get("items").isJsonArray()) return root.getAsJsonArray("items").size();
		if (root.has("waypoints") && root.get("waypoints").isJsonArray()) return root.getAsJsonArray("waypoints").size();
		return 0;
	}

	static JsonObject readRawDimensionJson(String worldId, String dimId) {
		WaypointStorage.WorldLocation location = null;
		if (worldId != null && worldId.equals(WaypointsClient.getCurrentWorldId())) {
			location = WaypointStorage.getActiveLocation();
		}
		return readRawDimensionJson(location, worldId, dimId);
	}

	static JsonObject readRawDimensionJson(WaypointStorage.WorldLocation location, String worldId, String dimId) {
		Path path = location != null
			? ModPaths.worldDir(location.kind(), location.safeName()).resolve(ModPaths.dimensionFileName(dimId))
			: WaypointStorage.getPathForDimensionId(worldId, dimId);
		if (!Files.exists(path)) {
			return location != null ? readLegacyOnlyDimensionJson(worldId, dimId) : readExistingDimensionJson(worldId, dimId);
		}
		try {
			JsonElement el = GSON.fromJson(Files.readString(path), JsonElement.class);
			return el != null && el.isJsonObject() ? el.getAsJsonObject() : normalizeDimensionJson(el);
		} catch (Exception ignored) {
			return location != null ? readLegacyOnlyDimensionJson(worldId, dimId) : readExistingDimensionJson(worldId, dimId);
		}
	}

	static JsonObject readLegacyOnlyDimensionJson(String worldId, String dimensionId) {
		JsonObject empty = new JsonObject();
		empty.addProperty("version", 6);
		empty.add("waypoints", new JsonArray());
		if (worldId == null || worldId.isBlank()) {
			return empty;
		}

		String dimId = dimensionId == null || dimensionId.isBlank() ? WaypointStorage.DimensionKey.OVERWORLD.id : dimensionId;
		WaypointStorage.DimensionKey vanilla = WaypointStorage.DimensionKey.fromId(dimId);
		Path legacyWorldsPath = ModPaths.worldsDir().resolve(worldId).resolve(vanilla.fileName);
		Path legacyWorldDirPath = ModPaths.baseDir().resolve(worldId).resolve(vanilla.fileName);
		Path legacyOverworldPath = ModPaths.baseDir().resolve(worldId + ".json");
		Path chosen = null;
		if (Files.exists(legacyWorldsPath)) {
			chosen = legacyWorldsPath;
		} else if (Files.exists(legacyWorldDirPath)) {
			chosen = legacyWorldDirPath;
		} else if (vanilla == WaypointStorage.DimensionKey.OVERWORLD && Files.exists(legacyOverworldPath)) {
			chosen = legacyOverworldPath;
		}
		if (chosen == null) {
			return empty;
		}
		try {
			JsonElement el = GSON.fromJson(Files.readString(chosen), JsonElement.class);
			return normalizeDimensionJson(el);
		} catch (Exception ignored) {
			return empty;
		}
	}

	static ModPaths.WorldKind worldKindFromFolder(String folderName) {
		if (folderName == null) return null;
		for (ModPaths.WorldKind kind : ModPaths.WorldKind.values()) {
			if (folderName.equals(kind.folderName())) {
				return kind;
			}
		}
		return null;
	}
}
