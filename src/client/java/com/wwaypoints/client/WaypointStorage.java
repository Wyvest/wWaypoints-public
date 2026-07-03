package com.wwaypoints.client;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.core.BlockPos;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
/**
 * Handles per-world waypoint persistence.
 */
public class WaypointStorage {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int CURRENT_VERSION = 10;
	private static final int MAX_BACKUPS_PER_DIMENSION = 3;
	private static final DateTimeFormatter BACKUP_TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
	private static volatile WorldLocation activeLocation;
	private static volatile Boolean legacyColorLabelsOverrideForTests;
	public record LoadResult(
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		List<WaypointMenuNavigation.Entry> waypointMenuNavStack
	) {}
	public record WorldLocation(ModPaths.WorldKind kind, String safeName) {
		public WorldLocation {
			if (kind == null) kind = ModPaths.WorldKind.SINGLEPLAYER;
			if (safeName == null || safeName.isBlank()) safeName = "default";
			safeName = ModPaths.sanitizeForFilename(safeName);
		}
	}
	public static void setActiveLocation(WorldLocation location) {
		activeLocation = location;
	}
	public static WorldLocation getActiveLocation() {
		return activeLocation;
	}
	public static void clearActiveLocation() {
		activeLocation = null;
	}
	public static void setLegacyColorLabelsOverrideForTests(Boolean value) {
		legacyColorLabelsOverrideForTests = value;
	}
	public enum DimensionKey {
		OVERWORLD("minecraft:overworld", "overworld.json"),
		NETHER("minecraft:the_nether", "nether.json"),
		END("minecraft:the_end", "end.json");
		public final String id;
		public final String fileName;
		DimensionKey(String id, String fileName) {
			this.id = id;
			this.fileName = fileName;
		}
		public static DimensionKey fromId(String id) {
			if (id == null) return OVERWORLD;
			String normalized = id.trim().toLowerCase(java.util.Locale.ROOT);
			if ("minecraft:game_world".equals(normalized) || normalized.endsWith(":game_world")) {
				return OVERWORLD;
			}
			if ("minecraft:game_nether".equals(normalized) || normalized.endsWith(":game_nether") || "minecraft:nether".equals(normalized)) {
				return NETHER;
			}
			if ("minecraft:game_end".equals(normalized) || normalized.endsWith(":game_end") || "minecraft:end".equals(normalized)) {
				return END;
			}
			for (DimensionKey k : values()) {
				if (k.id.equals(normalized)) return k;
			}
			return OVERWORLD;
		}
	}
	private static Path getLegacyPath(String worldId) {
		return ModPaths.baseDir().resolve(worldId + ".json");
	}
	public static Path getPath(String worldId, DimensionKey dimension) {
		DimensionKey dim = dimension != null ? dimension : DimensionKey.OVERWORLD;
		WorldLocation loc = activeLocation;
		if (loc != null) {
			return ModPaths.worldDir(loc.kind(), loc.safeName()).resolve(ModPaths.dimensionFileName(dim.id));
		}
		Path dir = ModPaths.worldsDir().resolve(worldId);
		return dir.resolve(dim.fileName);
	}
	public static Path getPathForDimensionId(String worldId, String dimensionId) {
		WorldLocation loc = activeLocation;
		if (loc != null) {
			return ModPaths.worldDir(loc.kind(), loc.safeName()).resolve(ModPaths.dimensionFileName(dimensionId));
		}
		DimensionKey dim = DimensionKey.fromId(dimensionId);
		if (dim.id.equals(dimensionId)) {
			return getPath(worldId, dim);
		}
		return ModPaths.worldsDir().resolve(worldId).resolve(ModPaths.dimensionFileName(dimensionId));
	}
	public static List<String> listDimensionIdsForActiveLocation() {
		WorldLocation loc = activeLocation;
		if (loc == null) return List.of();
		Path dir = ModPaths.worldDir(loc.kind(), loc.safeName());
		if (!Files.isDirectory(dir)) return List.of();
		List<String> out = new ArrayList<>();
		try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
			stream.forEach(path -> {
				String name = path.getFileName().toString();
				if (!name.endsWith(".json") || name.endsWith(".tmp") || name.endsWith(".bak")) return;
				String stem = name.substring(0, name.length() - 5);
				String id;
				if ("minecraft_overworld".equals(stem)) id = "minecraft:overworld";
				else if ("minecraft_the_nether".equals(stem)) id = "minecraft:the_nether";
				else if ("minecraft_the_end".equals(stem)) id = "minecraft:the_end";
				else {
					int split = stem.indexOf('_');
					id = split > 0 ? stem.substring(0, split) + ":" + stem.substring(split + 1) : stem;
				}
				if (!out.contains(id)) out.add(id);
			});
		} catch (IOException ignored) {
		}
		return out;
	}
	private static Path getLegacyWorldDirPath(String worldId, DimensionKey dimension) {
		Path dir = ModPaths.baseDir().resolve(worldId);
		return dir.resolve(dimension != null ? dimension.fileName : DimensionKey.OVERWORLD.fileName);
	}
	private static Path getLegacyWorldsPath(String worldId, DimensionKey dimension) {
		Path dir = ModPaths.worldsDir().resolve(worldId);
		return dir.resolve(dimension != null ? dimension.fileName : DimensionKey.OVERWORLD.fileName);
	}
	private static void migrateLegacyWorldFolderIfNeeded(String worldId) {
		if (worldId == null || worldId.isBlank()) {
			return;
		}
		Path legacyDir = ModPaths.baseDir().resolve(worldId);
		Path newDir = ModPaths.worldsDir().resolve(worldId);
		if (!Files.exists(legacyDir) || Files.exists(newDir)) {
			return;
		}
		try {
			Files.createDirectories(newDir);
		} catch (IOException ignored) {
		}
		try {
			Files.walk(legacyDir).forEach(p -> {
				try {
					Path rel = legacyDir.relativize(p);
					Path dst = newDir.resolve(rel);
					if (Files.isDirectory(p)) {
						Files.createDirectories(dst);
					} else {
						try {
							Files.createDirectories(dst.getParent());
						} catch (IOException ignored) {
						}
						Files.copy(p, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
					}
				} catch (Exception ignored) {
				}
			});
		} catch (Exception ignored) {
		}
	}

	private static void migrateLegacyToOverworldIfNeeded(String worldId) {
		if (worldId == null || worldId.isBlank()) {
			return;
		}
		Path legacy = getLegacyPath(worldId);
		Path overworld = getLegacyWorldsPath(worldId, DimensionKey.OVERWORLD);
		if (!Files.exists(legacy) || Files.exists(overworld)) {
			return;
		}
		try {
			Files.createDirectories(overworld.getParent());
		} catch (IOException ignored) {
		}
		try {
			Files.copy(legacy, overworld, StandardCopyOption.COPY_ATTRIBUTES);
		} catch (IOException ignored) {
		}
	}

	public static boolean hasData(String worldId, DimensionKey dimension) {
		if (worldId == null || worldId.isBlank()) {
			return false;
		}
		DimensionKey dim = dimension != null ? dimension : DimensionKey.OVERWORLD;

		// Current location
		if (Files.exists(getPath(worldId, dim))) {
			return true;
		}
		// Legacy worlds folder
		if (Files.exists(getLegacyWorldsPath(worldId, dim))) {
			return true;
		}
		// Legacy per-world folder
		if (Files.exists(getLegacyWorldDirPath(worldId, dim))) {
			return true;
		}
		// Legacy overworld flat file
		if (dim == DimensionKey.OVERWORLD && Files.exists(getLegacyPath(worldId))) {
			return true;
		}
		return false;
	}

	public static boolean hasAnyData(String worldId) {
		if (worldId == null || worldId.isBlank()) {
			return false;
		}
		return hasData(worldId, DimensionKey.OVERWORLD)
			|| hasData(worldId, DimensionKey.NETHER)
			|| hasData(worldId, DimensionKey.END);
	}

	/**
	 * Safe migration helper when the world id scheme changes (e.g., singleplayer display-name -> save-folder name).
	 * Copies data from {@code fromWorldId} into {@code toWorldId} without overwriting existing files.
	 */
	public static void migrateWorldIdIfNeeded(String fromWorldId, String toWorldId) {
		if (fromWorldId == null || fromWorldId.isBlank() || toWorldId == null || toWorldId.isBlank()) {
			return;
		}
		if (fromWorldId.equals(toWorldId)) {
			return;
		}

		// Ensure any older layout for the legacy id is copied into the current worlds folder structure first.
		migrateLegacyWorldFolderIfNeeded(fromWorldId);
		migrateLegacyToOverworldIfNeeded(fromWorldId);

		Path srcDir = ModPaths.worldsDir().resolve(fromWorldId);
		if (!Files.exists(srcDir)) {
			return;
		}
		Path dstDir = ModPaths.worldsDir().resolve(toWorldId);
		try {
			Files.createDirectories(dstDir);
		} catch (IOException ignored) {
		}
		try {
			Files.walk(srcDir).forEach(p -> {
				try {
					Path rel = srcDir.relativize(p);
					Path dst = dstDir.resolve(rel);
					if (Files.isDirectory(p)) {
						Files.createDirectories(dst);
					} else {
						if (Files.exists(dst)) {
							return;
						}
						try {
							Files.createDirectories(dst.getParent());
						} catch (IOException ignored) {
						}
						Files.copy(p, dst, StandardCopyOption.COPY_ATTRIBUTES);
					}
				} catch (Exception ignored) {
				}
			});
		} catch (Exception ignored) {
		}
	}

	public static LoadResult load(String worldId, DimensionKey dimension) {
		migrateLegacyWorldFolderIfNeeded(worldId);
		migrateLegacyToOverworldIfNeeded(worldId);

		Path path = getPath(worldId, dimension != null ? dimension : DimensionKey.OVERWORLD);
		if (!Files.exists(path)) {
			path = getLegacyWorldsPath(worldId, dimension != null ? dimension : DimensionKey.OVERWORLD);
		}
		if (!Files.exists(path)) {
			// Legacy fallback: older versions stored per-world under `.minecraft/wwaypoints/<worldId>/...`
			path = getLegacyWorldDirPath(worldId, dimension != null ? dimension : DimensionKey.OVERWORLD);
		}
		if (!Files.exists(path) && (dimension == null || dimension == DimensionKey.OVERWORLD)) {
			// Legacy fallback for overworld (pre-dimension-scoped storage).
			path = getLegacyPath(worldId);
		}
		if (!Files.exists(path)) {
			return emptyLoadResult();
		}
		LoadResult loaded = tryLoad(path);
		if (loaded != null) {
			return loaded;
		}
		Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
		if (Files.exists(bak)) {
			loaded = tryLoad(bak);
			if (loaded != null) {
				return loaded;
			}
		}
		loaded = tryLoadLatestBackup(path);
		if (loaded != null) {
			return loaded;
		}
		return emptyLoadResult();
	}

	public static LoadResult loadByDimensionId(String worldId, String dimensionId) {
		DimensionKey vanilla = DimensionKey.fromId(dimensionId);
		String raw = dimensionId == null || dimensionId.isBlank() ? DimensionKey.OVERWORLD.id : dimensionId.trim().toLowerCase(java.util.Locale.ROOT);
		if (vanilla.id.equals(raw)) {
			return load(worldId, vanilla);
		}
		Path path = getPathForDimensionId(worldId, raw);
		if (!Files.exists(path)) {
			return emptyLoadResult();
		}
		LoadResult loaded = tryLoad(path);
		if (loaded != null) {
			return loaded;
		}
		Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
		if (Files.exists(bak)) {
			loaded = tryLoad(bak);
			if (loaded != null) {
				return loaded;
			}
		}
		loaded = tryLoadLatestBackup(path);
		if (loaded != null) {
			return loaded;
		}
		return emptyLoadResult();
	}

	private static LoadResult emptyLoadResult() {
		return new LoadResult(new ArrayList<>(), new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashSet<>(), new HashSet<>(), new ArrayList<>());
	}

	private static LoadResult tryLoadLatestBackup(Path path) {
		Path backupDir = backupDir(path);
		if (!Files.isDirectory(backupDir)) {
			return null;
		}
		String prefix = backupPrefix(path);
		try (java.util.stream.Stream<Path> stream = Files.list(backupDir)) {
			List<Path> backups = stream
				.filter(p -> {
					String name = p.getFileName().toString();
					return name.startsWith(prefix) && name.endsWith(".json");
				})
				.sorted((a, b) -> {
					try {
						return Files.getLastModifiedTime(b).compareTo(Files.getLastModifiedTime(a));
					} catch (IOException ignored) {
						return b.getFileName().toString().compareTo(a.getFileName().toString());
					}
				})
				.toList();
			for (Path backup : backups) {
				LoadResult loaded = tryLoad(backup);
				if (loaded != null) {
					return loaded;
				}
			}
		} catch (IOException ignored) {
		}
		return null;
	}

	private static LoadResult tryLoad(Path path) {
		try (BufferedReader reader = Files.newBufferedReader(path)) {
			JsonElement root = GSON.fromJson(reader, JsonElement.class);
			List<Waypoint> waypoints = new ArrayList<>();
			Map<String, ClumpData> clumpsById = new HashMap<>();
			Map<String, GroupData> groupsById = new HashMap<>();
			Map<String, FolderData> foldersById = new HashMap<>();
			Set<String> foldedGroupIds = new HashSet<>();
			Set<String> foldedFolderIds = new HashSet<>();
			List<WaypointMenuNavigation.Entry> navStack = new ArrayList<>();

			if (root == null) {
				return new LoadResult(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, navStack);
			}

			if (root.isJsonArray()) {
				// v1 legacy format: array of waypoint objects, no ids, no trap internals
				JsonArray array = root.getAsJsonArray();
				for (JsonElement element : array) {
					if (!element.isJsonObject()) continue;
					JsonObject obj = element.getAsJsonObject();
					String id = UUID.randomUUID().toString();
					readWaypointInto(id, obj, waypoints, clumpsById, groupsById, foldersById, true);
				}
				repairBuiltInPresetReferences(waypoints);
				return new LoadResult(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, navStack);
			}

			if (!root.isJsonObject()) {
				return new LoadResult(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, navStack);
			}

			JsonObject rootObj = root.getAsJsonObject();
			if (rootObj.has("format") && rootObj.get("format").getAsInt() >= 10 && rootObj.has("items") && rootObj.get("items").isJsonArray()) {
				return tryLoadV10(rootObj);
			}
			if (rootObj.has("foldedGroups") && rootObj.get("foldedGroups").isJsonArray()) {
				for (JsonElement el : rootObj.getAsJsonArray("foldedGroups")) {
					if (!el.isJsonPrimitive()) continue;
					String id = el.getAsString();
					if (id != null && !id.isBlank()) {
						foldedGroupIds.add(id);
					}
				}
			}
			if (rootObj.has("foldedFolders") && rootObj.get("foldedFolders").isJsonArray()) {
				for (JsonElement el : rootObj.getAsJsonArray("foldedFolders")) {
					if (!el.isJsonPrimitive()) continue;
					String id = el.getAsString();
					if (id != null && !id.isBlank()) {
						foldedFolderIds.add(id);
					}
				}
			}
			if (rootObj.has("navStack") && rootObj.get("navStack").isJsonArray()) {
				for (JsonElement el : rootObj.getAsJsonArray("navStack")) {
					if (!el.isJsonObject()) continue;
					JsonObject obj = el.getAsJsonObject();
					String typeRaw = obj.has("type") ? obj.get("type").getAsString() : null;
					String id = obj.has("id") ? obj.get("id").getAsString() : null;
					if (typeRaw == null || typeRaw.isBlank()) continue;
					try {
						WaypointMenuNavigation.ScopeType type = WaypointMenuNavigation.ScopeType.valueOf(typeRaw.trim().toUpperCase());
						if (type == WaypointMenuNavigation.ScopeType.ROOT) continue;
						if (id == null || id.isBlank()) continue;
						navStack.add(new WaypointMenuNavigation.Entry(type, id));
					} catch (Exception ignored) {
					}
				}
			}
			JsonArray array = rootObj.has("waypoints") && rootObj.get("waypoints").isJsonArray()
				? rootObj.getAsJsonArray("waypoints") : new JsonArray();
			for (JsonElement element : array) {
				if (!element.isJsonObject()) continue;
				JsonObject obj = element.getAsJsonObject();
				String id = obj.has("id") ? obj.get("id").getAsString() : UUID.randomUUID().toString();
				readWaypointInto(id, obj, waypoints, clumpsById, groupsById, foldersById, true);
			}

			repairBuiltInPresetReferences(waypoints);
			return new LoadResult(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, navStack);
		} catch (Exception ignored) {
			return null;
		}
	}

	private static LoadResult tryLoadV10(JsonObject rootObj) {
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

		for (JsonElement el : rootObj.getAsJsonArray("items")) {
			if (!el.isJsonObject()) continue;
			JsonObject item = el.getAsJsonObject();
			String id = item.has("id") ? item.get("id").getAsString() : UUID.randomUUID().toString();
			JsonObject legacy = v10ItemToLegacyWaypointJson(item);
			readWaypointInto(id, legacy, waypoints, clumpsById, groupsById, foldersById, false);
		}
		repairBuiltInPresetReferences(waypoints);
		return new LoadResult(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, navStack);
	}

	public static boolean repairBuiltInPresetReferences(List<Waypoint> waypoints) {
		if (waypoints == null || waypoints.isEmpty()) {
			return false;
		}
		boolean changed = false;
		for (Waypoint waypoint : waypoints) {
			if (waypoint == null || !waypoint.hasLabelComposition()) {
				continue;
			}
			LabelPreset current = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
			if (current != null && !current.isBuiltIn()) {
				continue;
			}
			String builtInId = matchingBuiltInId(waypoint.getLabelComposition());
			if (builtInId == null || builtInId.isBlank()) {
				continue;
			}
			if (current != null && builtInId.equals(current.builtInId)) {
				continue;
			}
			String presetId = LabelPresetStore.builtInPresetIdIfInstalled(builtInId);
			if (presetId == null || presetId.isBlank()) {
				continue;
			}
			waypoint.setSourcePresetId(presetId);
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
			LabelComposition builtIn = BuiltInPresets.compositionFor(builtInId);
			if (LabelCompositions.equals(waypoint.getLabelComposition(), builtIn)) {
				waypoint.clearLabelComposition();
			}
			changed = true;
		}
		return changed;
	}

	private static String matchingBuiltInId(LabelComposition composition) {
		if (composition == null) {
			return null;
		}
		for (BuiltInPresets.Definition def : BuiltInPresets.all()) {
			if (def == null || def.builtInId() == null) {
				continue;
			}
			LabelComposition builtIn = def.factory().get();
			if (LabelCompositions.equals(composition, builtIn)
				|| LabelCompositions.equalsIgnoringSourcedFields(composition, builtIn)) {
				return def.builtInId();
			}
		}
		return null;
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

	private static void readWaypointInto(
		String id,
		JsonObject obj,
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById,
		boolean legacyLabelMigration
	) {
		String name = obj.has("name") ? obj.get("name").getAsString() : "";
		if (name != null && name.matches("^\\s*WP\\s+\\d+\\s*$")) {
			name = "";
		}
		int x = obj.has("x") ? obj.get("x").getAsInt() : 0;
		int y = obj.has("y") ? obj.get("y").getAsInt() : 0;
		int z = obj.has("z") ? obj.get("z").getAsInt() : 0;
		// Legacy RGB support: if HSV isn't present, fall back to "color".
		int legacyRgb = obj.has("color") ? obj.get("color").getAsInt() : 0xFFFFFF;
		float hue = obj.has("h") ? obj.get("h").getAsFloat() : Float.NaN;
		float sat = obj.has("s") ? obj.get("s").getAsFloat() : Float.NaN;
		float val = obj.has("v") ? obj.get("v").getAsFloat() : Float.NaN;
		String iconId = obj.has("iconId") ? obj.get("iconId").getAsString() : "minecraft:grass_block";
		boolean locked = obj.has("locked") && obj.get("locked").getAsBoolean();
		boolean autoSupplyDrop = obj.has("autoSupplyDrop") && obj.get("autoSupplyDrop").getAsBoolean();
		boolean autoPickWaypoint = obj.has("autoPickWaypoint") && obj.get("autoPickWaypoint").getAsBoolean();
		boolean deathWaypoint = obj.has("deathWaypoint") && obj.get("deathWaypoint").getAsBoolean();
		Boolean deleteOnArrival = obj.has("deleteOnArrival") ? Boolean.valueOf(obj.get("deleteOnArrival").getAsBoolean()) : null;
		String rawType = obj.has("type") ? obj.get("type").getAsString() : "NORMAL";
		Waypoint.Type type =
			"CLUMP".equalsIgnoreCase(rawType) ? Waypoint.Type.CLUMP
				: ("GROUP".equalsIgnoreCase(rawType) ? Waypoint.Type.GROUP
				: ("FOLDER".equalsIgnoreCase(rawType) ? Waypoint.Type.FOLDER : Waypoint.Type.NORMAL));

		// Migration: legacy "Group Collapse: OFF" groups become folders.
		if (type == Waypoint.Type.GROUP && obj.has("collapseEnabled")) {
			try {
				boolean collapseEnabled = obj.get("collapseEnabled").getAsBoolean();
				if (!collapseEnabled) {
					type = Waypoint.Type.FOLDER;
				}
			} catch (Exception ignored) {
			}
		}

		Waypoint waypoint = new Waypoint(id, new BlockPos(x, y, z), name, legacyRgb, iconId, locked, type);
		if (obj.has("blockModelShape")) {
			waypoint.setBlockModelShape(BlockModelShape.fromJson(GSON, obj.get("blockModelShape")));
		}
		if (obj.has("dynamicY")) try { waypoint.setDynamicY(type == Waypoint.Type.NORMAL && obj.get("dynamicY").getAsBoolean()); if (waypoint.isDynamicY() && obj.has("dynamicYOffset")) waypoint.setDynamicYOffset(obj.get("dynamicYOffset").getAsDouble()); } catch (Exception ignored) {}
		if (!Float.isNaN(hue) && !Float.isNaN(sat) && !Float.isNaN(val)) {
			waypoint.setColorHsv(hue, sat, val);
		}

		Waypoint.LabelType labelType = null;
		if (obj.has("labelType")) {
			try {
				labelType = Waypoint.LabelType.valueOf(obj.get("labelType").getAsString().toUpperCase());
			} catch (IllegalArgumentException ignored) {
			}
		} else {
			// Migration: older versions always had icon ids; keep labels visible by default.
			labelType = (type == Waypoint.Type.GROUP || type == Waypoint.Type.FOLDER) ? Waypoint.LabelType.TEXT : Waypoint.LabelType.ICON;
		}

		Waypoint.IconLabelMode iconLabelMode = Waypoint.IconLabelMode.BLOCK;
		if (obj.has("iconLabelMode")) {
			try {
				iconLabelMode = Waypoint.IconLabelMode.valueOf(obj.get("iconLabelMode").getAsString().toUpperCase());
			} catch (IllegalArgumentException ignored) {
			}
		}

		Waypoint.DisplayMode displayMode = null;
		if (obj.has("displayMode")) {
			try {
				displayMode = Waypoint.DisplayMode.valueOf(obj.get("displayMode").getAsString().toUpperCase());
			} catch (IllegalArgumentException ignored) {
			}
		}
		if (displayMode == null) {
			Waypoint.LabelType normalized = labelType != null ? labelType : Waypoint.LabelType.NONE;
			// Migration: labelType NONE historically meant "no label" (block only).
			displayMode = normalized == Waypoint.LabelType.NONE ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH;
		}

		// Migration: old "textInitialOnly" lived under TEXT labels. It is now ICON mode (FIRST_LETTER).
		boolean legacyTextInitialOnly = obj.has("textInitialOnly") && obj.get("textInitialOnly").getAsBoolean();
		if (legacyTextInitialOnly && labelType == Waypoint.LabelType.TEXT) {
			labelType = Waypoint.LabelType.ICON;
			iconLabelMode = Waypoint.IconLabelMode.FIRST_LETTER;
		}
		// 0.0.6+: FIRST_LETTER is now a dedicated label type.
		if (labelType == Waypoint.LabelType.ICON && iconLabelMode == Waypoint.IconLabelMode.FIRST_LETTER) {
			labelType = Waypoint.LabelType.INITIAL;
		}

		// Legacy migration: old flat saves used HIDDEN as the hide marker. V10 stores
		// display mode and row visibility separately, so preserve HIDDEN there as
		// the no-render display mode.
		if (legacyLabelMigration && displayMode == Waypoint.DisplayMode.HIDDEN) {
			waypoint.setHidden(true);
			displayMode = Waypoint.DisplayMode.BOTH;
		}

		waypoint.setDisplayMode(displayMode);
		waypoint.setLabelType(labelType);
		waypoint.setIconLabelMode(iconLabelMode);
		waypoint.setAutoSupplyDrop(autoSupplyDrop);
		waypoint.setAutoPickWaypoint(autoPickWaypoint);
		waypoint.setDeathWaypoint(deathWaypoint);
		waypoint.setDeleteOnArrivalOverride(deleteOnArrival);
		if (!autoPickWaypoint && !obj.has("autoPickWaypoint") && com.wwaypoints.WaypointsClient.isAutoPickWaypoint(waypoint)) {
			waypoint.setAutoPickWaypoint(true);
		}
		if (obj.has("outlineOpacity")) {
			waypoint.setOutlineOpacityPercentOverride(obj.get("outlineOpacity").getAsInt());
		}
		if (obj.has("fillOpacity")) {
			waypoint.setFillOpacityPercentOverride(obj.get("fillOpacity").getAsInt());
		}
		if (!legacyLabelMigration && obj.has("outlineThickness")) {
			waypoint.setOutlineThicknessOverride(obj.get("outlineThickness").getAsFloat());
		}
		if (!legacyLabelMigration && obj.has("iconScale")) {
			waypoint.setIconScaleOverride(obj.get("iconScale").getAsFloat());
		}
		if (!legacyLabelMigration && obj.has("showDistance")) {
			waypoint.setShowDistanceOverride(obj.get("showDistance").getAsBoolean());
		}
		if (obj.has("renderThroughWalls")) {
			waypoint.setRenderThroughWallsOverride(obj.get("renderThroughWalls").getAsBoolean());
		}
		if (!legacyLabelMigration && obj.has("labelFadeStart") && obj.has("labelFadeEnd")) {
			try {
				float start = obj.get("labelFadeStart").getAsFloat();
				float end = obj.get("labelFadeEnd").getAsFloat();
				if (Float.isFinite(start) && Float.isFinite(end)) {
					start = Math.max(0.0f, Math.min(100.0f, start));
					end = Math.max(0.0f, Math.min(100.0f, end));
					if (start < end) {
						float tmp = start;
						start = end;
						end = tmp;
					}
					waypoint.setLabelFadeRangeOverride(start, end);
				}
			} catch (Exception ignored) {
			}
		}
		if (obj.has("hidden")) {
			try {
				waypoint.setHidden(obj.get("hidden").getAsBoolean());
			} catch (Exception ignored) {
			}
		}
		if (type == Waypoint.Type.FOLDER && obj.has("folderKeybind")) try { waypoint.setFolderNavigationKeybind(obj.get("folderKeybind").getAsString()); } catch (Exception ignored) {}
		if (type == Waypoint.Type.GROUP && obj.has("collapseDistance")) {
			try {
				float d = obj.get("collapseDistance").getAsFloat();
				if (Float.isFinite(d)) {
					waypoint.setGroupCollapseDistanceOverride(Math.max(0.0f, Math.min(128.0f, d)));
				}
			} catch (Exception ignored) {
			}
		}
		if (!waypoint.isHidden() && obj.has("tags") && obj.get("tags").isJsonArray()) {
			// Legacy migration: builtin:hidden tag.
			JsonArray tags = obj.getAsJsonArray("tags");
			for (JsonElement tagEl : tags) {
				if (!tagEl.isJsonPrimitive()) continue;
				String tagId = tagEl.getAsString();
				if ("builtin:hidden".equals(tagId)) {
					waypoint.setHidden(true);
					break;
				}
			}
		}
		if (obj.has("sourcePresetId")) {
			try {
				String presetId = obj.get("sourcePresetId").getAsString();
				if (presetId != null && !presetId.isBlank()) {
					waypoint.setSourcePresetId(presetId);
					waypoint.setLabelType(Waypoint.LabelType.STYLIST);
				}
			} catch (Exception ignored) {
			}
		}
		if (obj.has("pendingBlockIconResolution")) {
			try {
				waypoint.setPendingBlockIconResolution(obj.get("pendingBlockIconResolution").getAsBoolean());
			} catch (Exception ignored) {
			}
		}
		if (obj.has("labelComposition") && obj.get("labelComposition").isJsonObject()) {
			try {
				LabelComposition comp = GSON.fromJson(obj.get("labelComposition"), LabelComposition.class);
				if (comp != null) {
					waypoint.setLabelComposition(LabelCompositions.migrate(comp));
					waypoint.setLabelType(Waypoint.LabelType.STYLIST);
				}
			} catch (Exception ignored) {
			}
		}
		if (obj.has("labelGlobals") && obj.get("labelGlobals").isJsonObject()) {
			try {
				LabelGlobals globals = GSON.fromJson(obj.get("labelGlobals"), LabelGlobals.class);
				if (globals != null) {
					waypoint.setLabelGlobals(globals);
					waypoint.setLabelType(Waypoint.LabelType.STYLIST);
				}
			} catch (Exception ignored) {
			}
		}
		if (legacyLabelMigration) {
			applyLegacyLabelPresetMigration(waypoint, labelType, iconLabelMode);
		}
		waypoints.add(waypoint);

		if (type == Waypoint.Type.CLUMP) {
			ClumpData clumpData = new ClumpData(id);
			if (obj.has("open")) {
				clumpData.setOpen(obj.get("open").getAsBoolean());
			}
			boolean explicitMemberVisuals = false;
			if (obj.has("members") && obj.get("members").isJsonArray()) {
				JsonArray members = obj.getAsJsonArray("members");
				for (JsonElement memberEl : members) {
					if (!memberEl.isJsonObject()) continue;
					JsonObject memberObj = memberEl.getAsJsonObject();
					int mx = memberObj.has("x") ? memberObj.get("x").getAsInt() : 0;
					int my = memberObj.has("y") ? memberObj.get("y").getAsInt() : 0;
					int mz = memberObj.has("z") ? memberObj.get("z").getAsInt() : 0;
					String mName = memberObj.has("name") ? memberObj.get("name").getAsString() : (waypoint.getName() != null ? waypoint.getName() : "");
					int mColor = memberObj.has("color") ? memberObj.get("color").getAsInt() : waypoint.getColor();
					String mIcon = memberObj.has("iconId") ? memberObj.get("iconId").getAsString() : iconId;
					BlockModelShape blockModelShape = memberObj.has("blockModelShape") ? BlockModelShape.fromJson(GSON, memberObj.get("blockModelShape")) : null;
					explicitMemberVisuals |= memberObj.has("name") || memberObj.has("color") || memberObj.has("iconId");
					clumpData.putMember(new ClumpData.Member(new BlockPos(mx, my, mz), mName, mColor, mIcon, blockModelShape));
				}
			}
			if (!explicitMemberVisuals) {
				// Legacy clump members only stored positions; keep them synced to the clump container.
				clumpData.setAllColor(waypoint.getColor());
				clumpData.setAllIcon(iconId);
			}
			clumpsById.put(id, clumpData);
		}

		if (type == Waypoint.Type.GROUP) {
			GroupData groupData = new GroupData(id);
			if (obj.has("groupMembers") && obj.get("groupMembers").isJsonArray()) {
				JsonArray members = obj.getAsJsonArray("groupMembers");
				for (JsonElement memberEl : members) {
					if (!memberEl.isJsonPrimitive()) continue;
					String memberId = memberEl.getAsString();
					groupData.addMember(memberId);
				}
			}
			groupsById.put(id, groupData);
		}

		if (type == Waypoint.Type.FOLDER) {
			FolderData folderData = new FolderData(id);
			JsonArray members = null;
			if (obj.has("folderMembers") && obj.get("folderMembers").isJsonArray()) {
				members = obj.getAsJsonArray("folderMembers");
			} else if (obj.has("groupMembers") && obj.get("groupMembers").isJsonArray()) {
				// Migration: collapsed-off groups stored their children under "groupMembers".
				members = obj.getAsJsonArray("groupMembers");
			}
			if (members != null) {
				for (JsonElement memberEl : members) {
					if (!memberEl.isJsonPrimitive()) continue;
					String memberId = memberEl.getAsString();
					folderData.addMember(memberId);
				}
			}
			foldersById.put(id, folderData);
		}
	}

	private static void applyLegacyLabelPresetMigration(
		Waypoint waypoint,
		Waypoint.LabelType legacyLabelType,
		Waypoint.IconLabelMode legacyIconLabelMode
	) {
		if (waypoint == null) {
			return;
		}
		waypoint.clearSourcePresetId();
		waypoint.clearLabelComposition();
		waypoint.clearLabelGlobals();
		waypoint.clearPendingBlockIconResolution();

		Waypoint.DisplayMode displayMode = waypoint.getDisplayMode();
		if (legacyLabelType == null || legacyLabelType == Waypoint.LabelType.NONE || displayMode == null || !displayMode.includesLabel()) {
			waypoint.setDisplayMode(Waypoint.DisplayMode.BLOCK_ONLY);
			waypoint.setLabelType(Waypoint.LabelType.NONE);
			return;
		}

		boolean colored = legacyColorLabelsEnabled();
		String builtInId = switch (legacyLabelType) {
			case TEXT -> colored ? "builtin.text_colored" : "builtin.text";
			case ICON, INITIAL -> colored ? "builtin.icon_colored" : "builtin.icon";
			default -> "";
		};
		if (builtInId.isBlank()) {
			waypoint.setLabelType(legacyLabelType);
			return;
		}

		String presetId = LabelPresetStore.builtInPresetId(builtInId);
		if (presetId == null || presetId.isBlank()) {
			waypoint.setLabelType(legacyLabelType);
			return;
		}

		waypoint.setSourcePresetId(presetId);
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		if (legacyLabelType == Waypoint.LabelType.ICON && legacyIconLabelMode == Waypoint.IconLabelMode.BLOCK) {
			LabelComposition blockIcon = BuiltInPresets.compositionFor(builtInId);
			if (blockIcon != null && blockIcon.icon != null) {
				blockIcon.icon.source = IconElement.Source.BLOCK;
				blockIcon.icon.iconId = waypoint.getIconId();
				waypoint.setLabelComposition(blockIcon);
			}
		}
	}

	private static boolean legacyColorLabelsEnabled() {
		if (legacyColorLabelsOverrideForTests != null) {
			return legacyColorLabelsOverrideForTests;
		}
		try {
			ModConfig cfg = com.wwaypoints.WaypointsClient.getConfig();
			if (cfg != null && cfg.legacyColorLabelsForPresetMigration != null) {
				return cfg.legacyColorLabelsForPresetMigration;
			}
			return cfg != null && cfg.colorLabels;
		} catch (Throwable ignored) {
			return false;
		}
	}

	public static void save(
		String worldId,
		DimensionKey dimension,
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds
	) {
		save(worldId, dimension, waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, null);
	}

	public static void save(
		String worldId,
		DimensionKey dimension,
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		List<WaypointMenuNavigation.Entry> waypointMenuNavStack
	) {
		Path path = getPath(worldId, dimension != null ? dimension : DimensionKey.OVERWORLD);
		writeRoot(path, waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, waypointMenuNavStack);
	}

	public static void saveByDimensionId(
		String worldId,
		String dimensionId,
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		List<WaypointMenuNavigation.Entry> waypointMenuNavStack
	) {
		Path path = getPathForDimensionId(worldId, dimensionId);
		writeRoot(path, waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, waypointMenuNavStack);
	}

	private static JsonObject buildV10Root(
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		List<WaypointMenuNavigation.Entry> waypointMenuNavStack
	) {
		JsonObject root = new JsonObject();
		root.addProperty("schema", "wwaypoints.dimension");
		root.addProperty("format", CURRENT_VERSION);
		root.add("uiState", buildUiState(foldedGroupIds, foldedFolderIds, waypointMenuNavStack));
		JsonArray items = new JsonArray();
		if (waypoints != null) {
			for (Waypoint waypoint : waypoints) {
				JsonObject item = buildV10Item(waypoint, clumpsById, groupsById, foldersById);
				if (item != null) {
					items.add(item);
				}
			}
		}
		root.add("items", items);
		return root;
	}

	private static JsonObject buildUiState(Set<String> foldedGroupIds, Set<String> foldedFolderIds, List<WaypointMenuNavigation.Entry> waypointMenuNavStack) {
		JsonObject ui = new JsonObject();
		JsonObject collapsed = new JsonObject();
		collapsed.add("groups", stringArray(foldedGroupIds));
		collapsed.add("folders", stringArray(foldedFolderIds));
		ui.add("collapsed", collapsed);
		JsonArray nav = new JsonArray();
		if (waypointMenuNavStack != null) {
			for (WaypointMenuNavigation.Entry entry : waypointMenuNavStack) {
				if (entry == null || entry.type() == null || entry.type() == WaypointMenuNavigation.ScopeType.ROOT) continue;
				String id = entry.id();
				if (id == null || id.isBlank()) continue;
				JsonObject obj = new JsonObject();
				obj.addProperty("type", entry.type().name().toLowerCase(java.util.Locale.ROOT));
				obj.addProperty("id", id);
				nav.add(obj);
			}
		}
		ui.add("navStack", nav);
		return ui;
	}

	private static JsonArray stringArray(Set<String> values) {
		JsonArray out = new JsonArray();
		if (values != null) {
			for (String value : values) {
				if (value != null && !value.isBlank()) {
					out.add(value);
				}
			}
		}
		return out;
	}

	private static JsonObject buildV10Item(Waypoint waypoint, Map<String, ClumpData> clumpsById, Map<String, GroupData> groupsById, Map<String, FolderData> foldersById) {
		if (waypoint == null) return null;
		JsonObject item = new JsonObject();
		item.addProperty("id", waypoint.getId());
		item.addProperty("type", switch (waypoint.getType()) {
			case CLUMP -> "clump";
			case GROUP -> "group";
			case FOLDER -> "folder";
			case NORMAL -> "waypoint";
		});
		item.addProperty("name", waypoint.getName());
		JsonArray pos = new JsonArray();
		pos.add(waypoint.getX());
		pos.add(waypoint.getY());
		pos.add(waypoint.getZ());
		item.add("pos", pos);
		JsonObject color = new JsonObject();
		color.addProperty("h", waypoint.getHueDeg());
		color.addProperty("s", waypoint.getSaturation());
		color.addProperty("v", waypoint.getValue());
		item.add("color", color);
		item.addProperty("icon", waypoint.getIconId());
		JsonObject display = new JsonObject();
		display.addProperty("mode", waypoint.getDisplayMode().name().toLowerCase(java.util.Locale.ROOT));
		display.addProperty("hidden", waypoint.isHidden());
		display.addProperty("locked", waypoint.isLocked());
		item.add("display", display);
		JsonObject properties = buildV10Properties(waypoint);
		if (!properties.isEmpty()) {
			item.add("properties", properties);
		}
		item.add("label", buildV10Label(waypoint));
		if (waypoint.getBlockModelShape() != null) {
			item.add("blockModelShape", GSON.toJsonTree(waypoint.getBlockModelShape()));
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			ClumpData clump = clumpsById != null ? clumpsById.get(waypoint.getId()) : null;
			item.addProperty("open", clump == null || clump.isOpen());
			JsonArray blocks = new JsonArray();
			if (clump != null) {
				for (ClumpData.Member member : clump.getMembersByPos().values()) {
					if (member == null || member.pos() == null) continue;
					JsonObject block = new JsonObject();
					JsonArray blockPos = new JsonArray();
					blockPos.add(member.pos().getX());
					blockPos.add(member.pos().getY());
					blockPos.add(member.pos().getZ());
					block.add("pos", blockPos);
					if (member.name() != null && !member.name().isBlank()) {
						block.addProperty("name", member.name());
					}
					block.addProperty("color", member.color());
					if (member.iconId() != null && !member.iconId().isBlank()) {
						block.addProperty("icon", member.iconId());
					}
					if (member.blockModelShape() != null) {
						block.add("blockModelShape", GSON.toJsonTree(member.blockModelShape()));
					}
					blocks.add(block);
				}
			}
			item.add("blocks", blocks);
		} else if (waypoint.getType() == Waypoint.Type.GROUP) {
			GroupData group = groupsById != null ? groupsById.get(waypoint.getId()) : null;
			item.add("members", idListArray(group != null ? group.getMemberIds() : List.of()));
		} else if (waypoint.getType() == Waypoint.Type.FOLDER) {
			FolderData folder = foldersById != null ? foldersById.get(waypoint.getId()) : null;
			item.add("members", idListArray(folder != null ? folder.getMemberIds() : List.of()));
		}
		return item;
	}

	private static JsonArray idListArray(List<String> ids) {
		JsonArray out = new JsonArray();
		if (ids != null) {
			for (String id : ids) {
				if (id != null && !id.isBlank()) {
					out.add(id);
				}
			}
		}
		return out;
	}

	private static JsonObject buildV10Properties(Waypoint waypoint) {
		JsonObject props = new JsonObject();
		if (waypoint.isAutoSupplyDrop()) props.addProperty("autoSupplyDrop", true);
		if (waypoint.isAutoPickWaypoint()) props.addProperty("autoPickWaypoint", true);
		if (waypoint.isDeathWaypoint()) props.addProperty("deathWaypoint", true);
		if ((waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint()) && waypoint.hasDeleteOnArrivalOverride()) {
			props.addProperty("deleteOnArrival", waypoint.isDeleteOnArrival());
		}
		if (waypoint.hasOutlineOpacityPercentOverride()) props.addProperty("outlineOpacity", waypoint.getOutlineOpacityPercentOverride());
		if (waypoint.hasFillOpacityPercentOverride()) props.addProperty("fillOpacity", waypoint.getFillOpacityPercentOverride());
		if (waypoint.hasOutlineThicknessOverride()) props.addProperty("outlineThickness", waypoint.getOutlineThicknessOverride());
		if (waypoint.hasIconScaleOverride()) props.addProperty("iconScale", waypoint.getIconScaleOverride());
		if (waypoint.hasShowDistanceOverride() && waypoint.getShowDistanceOverride() != null) props.addProperty("showDistance", waypoint.getShowDistanceOverride());
		if (waypoint.hasRenderThroughWallsOverride() && waypoint.getRenderThroughWallsOverride() != null) props.addProperty("renderThroughWalls", waypoint.getRenderThroughWallsOverride());
		if (waypoint.hasLabelFadeRangeOverride()) {
			props.addProperty("labelFadeStart", waypoint.getLabelFadeStartBlocksOverride());
			props.addProperty("labelFadeEnd", waypoint.getLabelFadeEndBlocksOverride());
		}
		if (waypoint.isDynamicY()) { props.addProperty("dynamicY", true); if (Math.abs(waypoint.getDynamicYOffset()) > 0.0000001) props.addProperty("dynamicYOffset", waypoint.getDynamicYOffset()); }
		if (waypoint.getType() == Waypoint.Type.GROUP && waypoint.hasGroupCollapseDistanceOverride()) {
			props.addProperty("collapseDistance", waypoint.getGroupCollapseDistanceOverride());
		}
		if (waypoint.getType() == Waypoint.Type.FOLDER && waypoint.hasFolderNavigationKeybind()) props.addProperty("folderKeybind", waypoint.getFolderNavigationKeybind());
		return props;
	}

	private static JsonObject buildV10Label(Waypoint waypoint) {
		JsonObject label = new JsonObject();
		String sourcePresetId = waypoint.getSourcePresetId();
		if (sourcePresetId != null && !sourcePresetId.isBlank()) {
			label.addProperty("preset", sourcePresetId);
		} else {
			label.add("preset", JsonNull.INSTANCE);
		}
		if (waypoint.hasPendingBlockIconResolution()) {
			label.addProperty("pendingBlockIconResolution", true);
		}
		LabelComposition wpComp = waypoint.getLabelComposition();
		LabelGlobals wpGlobals = waypoint.getLabelGlobals();
		if (isSpecialWaypoint(waypoint)) {
			if (wpComp == null) {
				LabelComposition effective = LabelPresetStore.effectiveComposition(waypoint, com.wwaypoints.WaypointsClient.getConfig());
				wpComp = effective != null ? LabelCompositions.deepCopy(effective) : null;
			}
			if (wpGlobals == null) {
				LabelGlobals effective = LabelPresetStore.effectiveGlobals(waypoint);
				wpGlobals = effective != null ? LabelGlobals.copy(effective) : null;
			}
		}
		JsonObject customizations = new JsonObject();
		if (sourcePresetId != null && !sourcePresetId.isBlank()) {
			LabelComposition presetComp = LabelPresetStore.getCompositionForPresetId(sourcePresetId);
			LabelGlobals presetGlobals = LabelPresetStore.getGlobalsForPresetId(sourcePresetId);
			if (wpComp != null) {
				customizations.add("composition", GSON.toJsonTree(wpComp));
			}
			if (wpGlobals != null && (presetGlobals == null || !LabelGlobals.equals(wpGlobals, presetGlobals))) {
				customizations.add("globals", GSON.toJsonTree(wpGlobals));
			}
		} else {
			if (wpComp != null) customizations.add("composition", GSON.toJsonTree(wpComp));
			if (wpGlobals != null) customizations.add("globals", GSON.toJsonTree(wpGlobals));
		}
		boolean customized = !customizations.isEmpty();
		label.addProperty("customized", customized);
		label.add("customizations", customized ? customizations : JsonNull.INSTANCE);
		return label;
	}

	private static boolean isSpecialWaypoint(Waypoint waypoint) {
		return waypoint != null
			&& waypoint.getType() == Waypoint.Type.NORMAL
			&& (waypoint.isDeathWaypoint()
				|| waypoint.isAutoSupplyDrop()
				|| waypoint.isAutoPickWaypoint()
				|| com.wwaypoints.WaypointsClient.isAutoPickWaypoint(waypoint));
	}

	private static void writeRoot(
		Path path,
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		List<WaypointMenuNavigation.Entry> waypointMenuNavStack
	) {
		SaveMigration.ensureOldDataBackupIfNeeded();
		try {
			Files.createDirectories(path.getParent());
		} catch (IOException ignored) {}
		Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
		JsonObject root = buildV10Root(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, waypointMenuNavStack);

		try (BufferedWriter writer = Files.newBufferedWriter(tmp)) {
			GSON.toJson(root, writer);
		} catch (IOException ignored) {
			return;
		}
		if (tryLoad(tmp) == null) {
			try {
				Files.deleteIfExists(tmp);
			} catch (IOException ignored) {
			}
			return;
		}
		try {
			if (Files.exists(path) && sameFileContent(path, tmp)) {
				Files.deleteIfExists(tmp);
				pruneBackups(path);
				return;
			}
		} catch (IOException ignored) {
		}
		try {
			if (Files.exists(path)) {
				writeBackup(path);
			}
		} catch (IOException ignored) {
		}
		try {
			Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException ignored) {
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored2) {
			}
		}
		pruneBackups(path);
	}

	private static Path backupDir(Path path) {
		Path parent = path != null ? path.getParent() : null;
		return (parent != null ? parent : Path.of(".")).resolve("backups");
	}

	private static String backupPrefix(Path path) {
		String name = path != null && path.getFileName() != null ? path.getFileName().toString() : "unknown.json";
		if (name.endsWith(".json")) {
			name = name.substring(0, name.length() - 5);
		}
		return name + ".";
	}

	private static void writeBackup(Path path) throws IOException {
		Path dir = backupDir(path);
		Files.createDirectories(dir);
		if (tryLoad(path) == null) {
			pruneBackups(path);
			return;
		}
		if (hasMatchingBackup(path)) {
			pruneBackups(path);
			return;
		}
		String stamp = LocalDateTime.now().format(BACKUP_TIMESTAMP);
		Path backup = dir.resolve(backupPrefix(path) + stamp + ".json");
		int suffix = 1;
		while (Files.exists(backup)) {
			backup = dir.resolve(backupPrefix(path) + stamp + "-" + suffix++ + ".json");
		}
		Files.copy(path, backup, StandardCopyOption.COPY_ATTRIBUTES);
		pruneBackups(path);
	}

	private static boolean hasMatchingBackup(Path path) {
		Path dir = backupDir(path);
		if (!Files.isDirectory(dir)) {
			return false;
		}
		String prefix = backupPrefix(path);
		try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
			for (Path backup : stream
				.filter(p -> {
					String name = p.getFileName().toString();
					return name.startsWith(prefix) && name.endsWith(".json");
				})
				.toList()) {
				try {
					if (sameFileContent(path, backup)) {
						return true;
					}
				} catch (IOException ignored) {
				}
			}
		} catch (IOException ignored) {
		}
		return false;
	}

	private static boolean isLoadableBackup(Path backup) {
		return tryLoad(backup) != null;
	}

	private static void pruneBackups(Path path) {
		Path dir = backupDir(path);
		if (!Files.isDirectory(dir)) {
			return;
		}
		String prefix = backupPrefix(path);
		try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
			List<Path> backups = stream
				.filter(p -> {
					String name = p.getFileName().toString();
					return name.startsWith(prefix) && name.endsWith(".json");
				})
				.sorted((a, b) -> {
					try {
						return Files.getLastModifiedTime(b).compareTo(Files.getLastModifiedTime(a));
					} catch (IOException ignored) {
						return b.getFileName().toString().compareTo(a.getFileName().toString());
					}
				})
				.toList();
			List<Path> uniqueBackups = new ArrayList<>();
			List<Path> invalidBackups = new ArrayList<>();
			for (Path backup : backups) {
				if (!isLoadableBackup(backup)) {
					invalidBackups.add(backup);
					continue;
				}
				boolean duplicate = false;
				for (Path kept : uniqueBackups) {
					try {
						if (sameFileContent(backup, kept)) {
							duplicate = true;
							break;
						}
					} catch (IOException ignored) {
					}
				}
				if (duplicate) {
					try {
						Files.deleteIfExists(backup);
					} catch (IOException ignored) {
					}
				} else {
					uniqueBackups.add(backup);
				}
			}
			if (!uniqueBackups.isEmpty()) {
				for (Path backup : invalidBackups) {
					try {
						Files.deleteIfExists(backup);
					} catch (IOException ignored) {
					}
				}
			}
			for (int i = MAX_BACKUPS_PER_DIMENSION; i < uniqueBackups.size(); i++) {
				try {
					Files.deleteIfExists(uniqueBackups.get(i));
				} catch (IOException ignored) {
				}
			}
		} catch (IOException ignored) {
		}
	}

	private static boolean sameFileContent(Path a, Path b) throws IOException {
		if (a == null || b == null || !Files.isRegularFile(a) || !Files.isRegularFile(b)) {
			return false;
		}
		if (Files.size(a) != Files.size(b)) {
			return false;
		}
		return Files.mismatch(a, b) == -1L;
	}
}
