package com.wwaypoints.client;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
	static record PreparedSave(Path path, JsonObject root) {}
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

	public static Path getPath(String worldId, DimensionKey dimension) {
		return WaypointStoragePaths.getPath(worldId, dimension);
	}

	public static Path getPathForDimensionId(String worldId, String dimensionId) {
		return WaypointStoragePaths.getPathForDimensionId(worldId, dimensionId);
	}

	/** The save catalog cannot reconstruct underscores in namespaces or slashes in paths. */
	public static boolean sameDimensionFile(WorldLocation location, String first, String second) {
		return java.util.Objects.equals(first, second)
			|| WaypointStoragePaths.dimensionFileName(location, first).equals(WaypointStoragePaths.dimensionFileName(location, second));
	}

	public static List<String> listDimensionIdsForActiveLocation() {
		return WaypointStoragePaths.listDimensionIdsForActiveLocation();
	}

	public static boolean hasData(String worldId, DimensionKey dimension) {
		return WaypointStoragePaths.hasData(worldId, dimension);
	}

	public static boolean hasAnyData(String worldId) {
		return WaypointStoragePaths.hasAnyData(worldId);
	}

	public static void migrateWorldIdIfNeeded(String fromWorldId, String toWorldId) {
		WaypointStoragePaths.migrateWorldIdIfNeeded(fromWorldId, toWorldId);
	}

	public static LoadResult load(String worldId, DimensionKey dimension) {
		WaypointSaveQueue.flush();
		WaypointStoragePaths.migrateLegacyWorldFolderIfNeeded(worldId);
		WaypointStoragePaths.migrateLegacyToOverworldIfNeeded(worldId);

		DimensionKey dim = dimension != null ? dimension : DimensionKey.OVERWORLD;
		List<Path> candidates = new ArrayList<>(List.of(getPath(worldId, dim),
			WaypointStoragePaths.getLegacyWorldsPath(worldId, dim),
			WaypointStoragePaths.getLegacyWorldDirPath(worldId, dim)));
		if (dim == DimensionKey.OVERWORLD) candidates.add(WaypointStoragePaths.getLegacyPath(worldId));
		for (Path path : candidates) {
			// Recovered LAN copies may contain only backups after an interrupted old save.
			LoadResult loaded = tryLoadWithBackups(path);
			if (loaded != null) return loaded;
			if (Files.exists(path)) return emptyLoadResult();
		}
		return emptyLoadResult();
	}

	public static LoadResult loadByDimensionId(String worldId, String dimensionId) {
		DimensionKey vanilla = DimensionKey.fromId(dimensionId);
		String raw = dimensionId == null || dimensionId.isBlank() ? DimensionKey.OVERWORLD.id : dimensionId.trim().toLowerCase(java.util.Locale.ROOT);
		if (vanilla.id.equals(raw)) {
			return load(worldId, vanilla);
		}
		WaypointSaveQueue.flush();
		Path path = getPathForDimensionId(worldId, raw);
		LoadResult loaded = tryLoadWithBackups(path);
		return loaded != null ? loaded : emptyLoadResult();
	}

	static LoadResult tryLoadWithBackups(Path path) {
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
		return loaded != null ? loaded : tryLoad(path.resolveSibling(path.getFileName() + ".pre-v11.bak"));
	}

	private static LoadResult emptyLoadResult() {
		return new LoadResult(new ArrayList<>(), new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashSet<>(), new HashSet<>(), new ArrayList<>());
	}

	private static LoadResult tryLoadLatestBackup(Path path) {
		Path backupDir = WaypointBackupStore.backupDir(path);
		if (!Files.isDirectory(backupDir)) {
			return null;
		}
		try (java.util.stream.Stream<Path> stream = Files.list(backupDir)) {
			List<Path> backups = stream
				.filter(p -> {
					return WaypointBackupStore.isBackupOf(path, p);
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

	static LoadResult tryLoad(Path path) {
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
				rememberLegacyClumps(waypoints, clumpsById);
				return new LoadResult(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, navStack);
			}

			if (!root.isJsonObject()) {
				return new LoadResult(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, navStack);
			}

			JsonObject rootObj = root.getAsJsonObject();
			if (rootObj.has("format") && rootObj.get("format").getAsInt() >= 10 && rootObj.has("items") && rootObj.get("items").isJsonArray()) {
				return WaypointStorageV10Reader.loadV10(rootObj);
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
			rememberLegacyClumps(waypoints, clumpsById);
			return new LoadResult(waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, navStack);
		} catch (Exception ignored) {
			return null;
		}
	}

	private static void rememberLegacyClumps(List<Waypoint> waypoints, Map<String, ClumpData> clumps) {
		for (Waypoint waypoint : waypoints) {
			ClumpData clump = clumps.get(waypoint.getId());
			if (clump != null) WaypointStorageSerializer.rememberLoaded(waypoint, clump, null, false);
		}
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

	static void readWaypointInto(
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
		WaypointSaveQueue.flush();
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
		WaypointSaveQueue.flush();
		Path path = getPathForDimensionId(worldId, dimensionId);
		writeRoot(path, waypoints, clumpsById, groupsById, foldersById, foldedGroupIds, foldedFolderIds, waypointMenuNavStack);
	}

	public static void saveByDimensionIdAsync(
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
		saveByDimensionIdAsync(worldId, dimensionId, waypoints, clumpsById, groupsById, foldersById,
			foldedGroupIds, foldedFolderIds, waypointMenuNavStack, null);
	}

	/** The observer sees the same immutable snapshot queued for persistence on the caller's thread. */
	public static void saveByDimensionIdAsync(String worldId, String dimensionId, List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById, Map<String, GroupData> groupsById, Map<String, FolderData> foldersById,
		Set<String> foldedGroupIds, Set<String> foldedFolderIds, List<WaypointMenuNavigation.Entry> waypointMenuNavStack,
		java.util.function.Consumer<JsonObject> observer) {
		Path path = getPathForDimensionId(worldId, dimensionId);
		JsonObject root = WaypointStorageSerializer.buildRoot(waypoints, clumpsById, groupsById, foldersById,
			foldedGroupIds, foldedFolderIds, waypointMenuNavStack);
		WaypointSaveQueue.enqueue(new PreparedSave(path, root));
		if (observer != null) observer.accept(root);
	}

	public static void flushPendingSaves() {
		WaypointSaveQueue.flush();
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
		writePrepared(new PreparedSave(
			path,
			WaypointStorageSerializer.buildRoot(waypoints, clumpsById, groupsById, foldersById,
				foldedGroupIds, foldedFolderIds, waypointMenuNavStack)
		));
	}

	static void writePrepared(PreparedSave save) {
		if (save == null || save.path() == null || save.root() == null) {
			return;
		}
		WaypointStorageWriter.write(save.path(), save.root());
	}

}
