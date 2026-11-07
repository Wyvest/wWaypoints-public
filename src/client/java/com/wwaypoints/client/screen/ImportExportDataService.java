package com.wwaypoints.client.screen;

import com.google.gson.*;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.WaypointStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/** Saved-world copying and its detached positional merge projection. */
final class ImportExportDataService {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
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
				writeCopiedDimension(path, normalized);
			} catch (Exception failure) {
				org.slf4j.LoggerFactory.getLogger("wwaypoints").warn("Could not copy saved waypoints", failure);
				return -1;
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
			if (existing.has("_readFailed")) return true;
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
			if (existingRoot.has("_readFailed")) return -1;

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
				boolean isGroup = "GROUP".equalsIgnoreCase(type) || "FOLDER".equalsIgnoreCase(type);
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
				String memberKey = "FOLDER".equalsIgnoreCase(type) ? "folderMembers" : "groupMembers";
				if (!"GROUP".equalsIgnoreCase(type) && !"FOLDER".equalsIgnoreCase(type)) continue;
				if (!obj.has(memberKey) || !obj.get(memberKey).isJsonArray()) continue;
				JsonArray members = obj.getAsJsonArray(memberKey);
				JsonArray outMembers = new JsonArray();
				for (JsonElement m : members) {
					if (!m.isJsonPrimitive()) continue;
					String old = m.getAsString();
					String mapped = idRemap.get(old);
					if (mapped != null && importedNewIds.contains(mapped)) {
						outMembers.add(mapped);
					}
				}
				obj.add(memberKey, outMembers);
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
				writeCopiedDimension(out, existingRoot);
			} catch (Exception failure) {
				org.slf4j.LoggerFactory.getLogger("wwaypoints").warn("Could not copy saved waypoints", failure);
				return -1;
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
			String memberKey = "FOLDER".equalsIgnoreCase(type) ? "folderMembers" : "groupMembers";
			if (!"GROUP".equalsIgnoreCase(type) && !"FOLDER".equalsIgnoreCase(type)) continue;
			if (!obj.has(memberKey) || !obj.get(memberKey).isJsonArray()) continue;
			JsonArray members = obj.getAsJsonArray(memberKey);
			JsonArray out = new JsonArray();
			for (JsonElement m : members) {
				if (!m.isJsonPrimitive()) continue;
				String id = m.getAsString();
				if (ids.contains(id)) {
					out.add(id);
				}
			}
			obj.add(memberKey, out);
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
			if (el == null || (!el.isJsonArray() && !el.isJsonObject())
                || (el.isJsonObject() && !el.getAsJsonObject().has("items") && !el.getAsJsonObject().has("waypoints")))
                throw new IllegalArgumentException("Invalid dimension");
			return normalizeDimensionJson(el);
		} catch (Exception failure) {
			empty.addProperty("_readFailed", true);
			return empty;
		}
	}

	private static void writeCopiedDimension(Path path, JsonObject projection) throws java.io.IOException {
        JsonObject nativeRoot = com.wwaypoints.client.WorldCopyDimensionCodec.encode(projection);
        if (!com.wwaypoints.client.AtomicJsonFile.write(path, GSON, nativeRoot))
            throw new java.io.IOException("Could not replace waypoint dimension");
    }

    static void backupIfExists(Path path) throws java.io.IOException {
        if (Files.exists(path)) Files.copy(path, path.resolveSibling(path.getFileName() + ".bak"),
            StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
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
		if (obj.has("uiState")) out.add("uiState", obj.get("uiState").deepCopy());
		if (obj.has("waypoints") && obj.get("waypoints").isJsonArray()) {
			return obj;
		}
		if (obj.has("items") && obj.get("items").isJsonArray()) {
			JsonArray waypoints = new JsonArray();
			for (JsonElement itemEl : com.wwaypoints.client.WaypointStorageV10Reader.expandedItems(obj)) {
				if (!itemEl.isJsonObject()) continue;
				JsonObject converted = v10ItemToLegacyJson(itemEl.getAsJsonObject());
				if (converted != null) {
					converted.add("_nativeCopyItem", itemEl.deepCopy());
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
		return com.wwaypoints.client.WaypointStorageV10Reader.toLegacyItem(item);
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

	static int dimensionItemCount(JsonObject root) {
		if (root == null) return 0;
		if (root.has("items") && root.get("items").isJsonArray()) return root.getAsJsonArray("items").size() + (root.has("v11Clumps") ? root.getAsJsonArray("v11Clumps").size() : 0);
		if (root.has("waypoints") && root.get("waypoints").isJsonArray()) return root.getAsJsonArray("waypoints").size();
		return 0;
	}

}
