package com.wwaypoints.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetResolver;
import com.wwaypoints.client.sharing.SharingEditAttribution;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Converts sharing payloads without changing the on-disk waypoint schema. */
public final class WaypointSharingCodec {
	private static final Gson GSON = new Gson();
	private static final String SHARING_METADATA = "sharing";
	private static final String APPEARANCE_POLICY = "appearancePolicy";

	private WaypointSharingCodec() {
	}

	public static JsonObject snapshotWaypoint(WaypointManager manager, Waypoint waypoint) {
		return snapshotWaypoint(manager, waypoint, AppearancePolicy.SHARE_APPEARANCE);
	}

	public static JsonObject snapshotWaypoint(WaypointManager manager, Waypoint waypoint, AppearancePolicy appearancePolicy) {
		return snapshot(manager, waypoint != null ? List.of(waypoint) : List.of(), appearancePolicy, false);
	}

	public static JsonObject snapshotSelection(
		WaypointManager manager,
		Collection<Waypoint> selection,
		AppearancePolicy appearancePolicy
	) {
		if (manager == null || selection == null || selection.isEmpty()) return emptySnapshot();
		List<Waypoint> items = new ArrayList<>();
		Set<String> included = new LinkedHashSet<>();
		ArrayDeque<String> queue = new ArrayDeque<>();
		for (Waypoint waypoint : selection) {
			if (waypoint != null) queue.add(waypoint.getId());
		}
		while (!queue.isEmpty()) {
			String id = queue.removeFirst();
			if (!included.add(id)) continue;
			Waypoint waypoint = manager.getById(id);
			if (waypoint == null) continue;
			items.add(waypoint);
			if (waypoint.getType() == Waypoint.Type.FOLDER) {
				FolderData folder = manager.getFolderData(id);
				if (folder != null) queue.addAll(folder.getMemberIds());
			} else if (waypoint.getType() == Waypoint.Type.GROUP) {
				GroupData group = manager.getGroupData(id);
				if (group != null) queue.addAll(group.getMemberIds());
			}
		}
		return snapshot(manager, items, appearancePolicy, false);
	}

	public static JsonObject snapshotFolder(WaypointManager manager, String folderId) {
		return snapshotFolder(manager, folderId, AppearancePolicy.SHARE_APPEARANCE);
	}

	public static JsonObject snapshotFolderUpdate(WaypointManager manager, String folderId, boolean owned, JsonObject snapshot) {
		// Members retain a legacy owner's policy until that owner upgrades; modern owners always publish full labels.
		return owned && appearancePolicy(snapshot) == AppearancePolicy.RECIPIENT_DEFAULTS
			? snapshotFolder(manager, folderId)
			: snapshot;
	}

	public static JsonObject snapshotFolder(WaypointManager manager, String folderId, AppearancePolicy appearancePolicy) {
		Waypoint folder = manager != null ? manager.getById(folderId) : null;
		FolderData data = manager != null ? manager.getFolderData(folderId) : null;
		if (folder == null || data == null || folder.getType() != Waypoint.Type.FOLDER) {
			return emptySnapshot();
		}
		List<Waypoint> items = new ArrayList<>();
		Set<String> included = new HashSet<>();
		ArrayDeque<String> queue = new ArrayDeque<>();
		queue.add(folderId);
		while (!queue.isEmpty()) {
			String id = queue.removeFirst();
			if (!included.add(id)) {
				continue;
			}
			Waypoint waypoint = manager.getById(id);
			if (waypoint == null) {
				continue;
			}
			items.add(waypoint);
			if (waypoint.getType() == Waypoint.Type.FOLDER) {
				FolderData children = manager.getFolderData(id);
				if (children != null) queue.addAll(children.getMemberIds());
			} else if (waypoint.getType() == Waypoint.Type.GROUP) {
				GroupData children = manager.getGroupData(id);
				if (children != null) queue.addAll(children.getMemberIds());
			}
		}
		return snapshot(manager, items, appearancePolicy, true);
	}

	public static Waypoint importOneTime(WaypointManager manager, JsonObject payload, String deliveryId) {
		if (!WaypointSharingSafety.acceptsIncoming(payload)) return null;
		if (manager == null || payload == null || deliveryId == null || deliveryId.isBlank()) {
			return null;
		}
		String localId = "shared-once-" + deliveryId;
		Waypoint existing = manager.getById(localId);
		if (existing != null) {
			return existing;
		}
		JsonObject copy = payload.deepCopy();
		JsonArray items = copy.getAsJsonArray("items");
		if (items == null || items.isEmpty() || !items.get(0).isJsonObject()) {
			return null;
		}
		Map<String, String> remappedIds = new HashMap<>();
		for (int index = 0; index < items.size(); index++) {
			JsonElement element = items.get(index);
			if (!element.isJsonObject()) continue;
			JsonObject item = element.getAsJsonObject();
			if (!item.has("id")) continue;
			String oldId = item.get("id").getAsString();
			remappedIds.put(oldId, index == 0 ? localId : localId + "-" + index);
		}
		for (JsonElement element : items) {
			if (!element.isJsonObject()) continue;
			JsonObject item = element.getAsJsonObject();
			if (item.has("id")) {
				String oldId = item.get("id").getAsString();
				String newId = remappedIds.get(oldId);
				if (newId != null) item.addProperty("id", newId);
			}
			JsonArray members = item.has("members") && item.get("members").isJsonArray()
				? item.getAsJsonArray("members") : null;
			if (members == null) continue;
			for (int index = 0; index < members.size(); index++) {
				String newId = remappedIds.get(members.get(index).getAsString());
				if (newId != null) members.set(index, new com.google.gson.JsonPrimitive(newId));
			}
		}
		copy.remove("uiState");
		WaypointStorage.LoadResult loaded = WaypointStorageV10Reader.loadV10(copy);
		merge(manager, loaded, Set.of(), appearancePolicy(payload));
		ReceivedWaypointHighlights.mark(manager, remappedIds.values());
		return manager.getById(localId);
	}

	public static String replaceSharedFolder(WaypointManager manager, String previousFolderId, JsonObject payload) {
		if (!WaypointSharingSafety.acceptsIncoming(payload)) return null;
		if (manager == null || payload == null) {
			return null;
		}
		JsonObject sharedPayload = payload.deepCopy();
		stripLocalOnlyFolderProperties(sharedPayload);
		stripFolderVisibility(sharedPayload);
		SharingEditAttribution.accept(sharedPayload);
		WaypointStorage.LoadResult loaded = WaypointStorageV10Reader.loadV10(sharedPayload);
		String incomingFolderId = loaded.waypoints().stream()
			.filter(waypoint -> waypoint != null && waypoint.getType() == Waypoint.Type.FOLDER)
			.map(Waypoint::getId)
			.findFirst()
			.orElse(null);
		if (incomingFolderId == null) {
			return null;
		}
		Set<String> removed = collectContainerTree(manager, previousFolderId);
		Set<String> receivedIds = new HashSet<>();
		for (Waypoint incoming : loaded.waypoints()) {
			if (incoming != null) {
				if (manager.getById(incoming.getId()) == null) receivedIds.add(incoming.getId());
				removed.add(incoming.getId());
			}
		}
		preserveLocalFolderVisibility(manager, loaded);
		merge(manager, loaded, removed, appearancePolicy(sharedPayload));
		// A newly received tree gets one arrival indicator; later additions highlight their own rows.
		if (receivedIds.contains(incomingFolderId)) receivedIds.retainAll(Set.of(incomingFolderId));
		ReceivedWaypointHighlights.mark(manager, receivedIds);
		manager.removeWaypointFromFolder(incomingFolderId);
		WaypointDataRevision.markExternalChange();
		// Imported defaults and label references can normalize on read. Compare later
		// edits with that local wire projection, not the pre-import representation.
		SharingEditAttribution.accept(snapshotFolder(manager, incomingFolderId, appearancePolicy(sharedPayload)));
		return incomingFolderId;
	}

	/** The received folder as this client would show it, without touching the player's waypoints. Null when refused. */
	public static JsonObject importedSnapshot(JsonObject payload) {
		WaypointManager scratch = new WaypointManager();
		String folderId = replaceSharedFolder(scratch, null, payload);
		if (folderId == null) return null;
		scratch.getById(folderId).setLocked(false);
		return snapshotFolder(scratch, folderId, appearancePolicy(payload));
	}

	public static Set<String> containerTreeIds(WaypointManager manager, String folderId) {
		return Set.copyOf(collectContainerTree(manager, folderId));
	}

	public static void removeFolderTree(WaypointManager manager, String folderId) {
		if (manager == null || folderId == null || folderId.isBlank()) return;
		Set<String> removed = collectContainerTree(manager, folderId);
		if (removed.isEmpty()) return;
		SharingEditAttribution.remove(removed);
		merge(manager, new WaypointStorage.LoadResult(
			List.of(), Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), List.of()
		), removed, AppearancePolicy.SHARE_APPEARANCE);
		WaypointDataRevision.markExternalChange();
	}

	public static String hash(JsonObject payload) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(payload.toString().getBytes(StandardCharsets.UTF_8));
			StringBuilder value = new StringBuilder(digest.length * 2);
			for (byte part : digest) value.append(String.format("%02x", part));
			return value.toString();
		} catch (Exception ignored) {
			return Integer.toHexString(payload.toString().hashCode());
		}
	}

	public static AppearancePolicy appearancePolicy(JsonObject payload) {
		if (payload == null || !payload.has(SHARING_METADATA) || !payload.get(SHARING_METADATA).isJsonObject()) {
			return AppearancePolicy.SHARE_APPEARANCE;
		}
		JsonObject sharing = payload.getAsJsonObject(SHARING_METADATA);
		if (!sharing.has(APPEARANCE_POLICY)) return AppearancePolicy.SHARE_APPEARANCE;
		try {
			return AppearancePolicy.fromWireValue(sharing.get(APPEARANCE_POLICY).getAsString());
		} catch (Exception ignored) {
			return AppearancePolicy.SHARE_APPEARANCE;
		}
	}

	private static JsonObject snapshot(
		WaypointManager manager,
		List<Waypoint> waypoints,
		AppearancePolicy appearancePolicy,
		boolean localFolderVisibility
	) {
		if (manager == null) return emptySnapshot();
		AppearancePolicy policy = appearancePolicy != null ? appearancePolicy : AppearancePolicy.SHARE_APPEARANCE;
		JsonObject root = WaypointStorageSerializer.buildLegacyRoot(
			waypoints,
			manager.getClumpsByIdInternal(),
			manager.getGroupsByIdInternal(),
			manager.getFoldersByIdInternal()
		);
		materializeAppearance(root, waypoints);
		stripLocalOnlyFolderProperties(root);
		if (localFolderVisibility) stripFolderVisibility(root);
		if (policy == AppearancePolicy.RECIPIENT_DEFAULTS) stripSharedAppearance(root);
		compactSnapshot(root);
		JsonObject sharing = new JsonObject();
		sharing.addProperty(APPEARANCE_POLICY, policy.wireValue);
		root.add(SHARING_METADATA, sharing);
		SharingEditAttribution.decorate(root);
		return root;
	}

	public static void compactSnapshot(JsonObject root) {
		root.add("items", WaypointStorageV10Reader.expandedItems(root));
		root.remove("v11Clumps");
		// Compression is a wire projection; it never changes the clump's local migration baseline.
		for (JsonElement element : root.getAsJsonArray("items")) {
			JsonObject item = element.getAsJsonObject();
			if (!"clump".equals(item.get("type").getAsString())) continue;
			try {
				JsonObject encoded = ClumpCuboidCodec.encode(item.getAsJsonArray("blocks"));
				item.add("blocks", encoded.get("blocks"));
				item.add("cuboids", encoded.get("cuboids"));
				root.addProperty("format", 11);
			} catch (IllegalArgumentException outsideCompactLimits) {
				// Preserve existing explicit imports; request validation still enforces all network limits.
			}
		}
	}

	private static void stripSharedAppearance(JsonObject root) {
		JsonArray items = root.getAsJsonArray("items");
		if (items == null) return;
		for (JsonElement element : items) {
			if (!element.isJsonObject()) continue;
			JsonObject item = element.getAsJsonObject();
			if (!"folder".equals(item.has("type") ? item.get("type").getAsString() : "")) {
				item.remove("icon");
				item.remove("label");
			}
			JsonArray blocks = item.has("blocks") && item.get("blocks").isJsonArray() ? item.getAsJsonArray("blocks") : null;
			if (blocks == null) continue;
			for (JsonElement block : blocks) {
				if (block.isJsonObject()) block.getAsJsonObject().remove("icon");
			}
		}
	}

	private static void materializeAppearance(JsonObject root, List<Waypoint> waypoints) {
		Map<String, Waypoint> byId = new HashMap<>();
		for (Waypoint waypoint : waypoints) {
			if (waypoint != null) byId.put(waypoint.getId(), waypoint);
		}
		JsonArray items = root.getAsJsonArray("items");
		if (items == null) return;
		for (JsonElement element : items) {
			if (!element.isJsonObject()) continue;
			JsonObject item = element.getAsJsonObject();
			Waypoint waypoint = byId.get(item.has("id") ? item.get("id").getAsString() : "");
			if (waypoint == null) continue;
			ModConfig config = WaypointsClient.getConfig();
			if (waypoint.getType() != Waypoint.Type.FOLDER) {
				materializeBlockProperties(item, WaypointSettingsResolver.resolve(waypoint, config));
			}
			LabelComposition composition = LabelPresetResolver.storedComposition(waypoint, config);
			LabelGlobals globals = LabelPresetResolver.storedGlobals(waypoint);
			String legacyBuiltIn = legacyBuiltInId(waypoint);
			if (composition == null && legacyBuiltIn != null) composition = BuiltInPresets.compositionFor(legacyBuiltIn);
			if (globals == null && legacyBuiltIn != null) globals = BuiltInPresets.globalsFor(legacyBuiltIn);
			if (composition == null && globals == null) continue;
			JsonObject label = item.has("label") && item.get("label").isJsonObject()
				? item.getAsJsonObject("label") : new JsonObject();
			label.add("preset", JsonNull.INSTANCE);
			JsonObject customizations = new JsonObject();
			if (composition != null) customizations.add("composition", GSON.toJsonTree(composition));
			if (globals != null) customizations.add("globals", GSON.toJsonTree(globals));
			label.addProperty("customized", true);
			label.add("customizations", customizations);
			item.add("label", label);
		}
	}

	private static void materializeBlockProperties(JsonObject item, ResolvedWaypointSettings settings) {
		JsonObject properties = item.has("properties") && item.get("properties").isJsonObject()
			? item.getAsJsonObject("properties") : new JsonObject();
		// Keep wire ordering stable whether values started as inherited defaults or stored overrides.
		item.remove("properties");
		properties.remove("outlineOpacity");
		properties.remove("fillOpacity");
		properties.remove("outlineThickness");
		properties.remove("renderThroughWalls");
		properties.addProperty("outlineOpacity", settings.outlineOpacityPercent);
		properties.addProperty("fillOpacity", settings.fillOpacityPercent);
		properties.addProperty("outlineThickness", settings.outlineThickness);
		properties.addProperty("renderThroughWalls", settings.renderThroughWalls);
		item.add("properties", properties);
	}

	private static String legacyBuiltInId(Waypoint waypoint) {
		return switch (waypoint.getLabelType()) {
			case TEXT -> "builtin.text";
			case ICON, INITIAL -> "builtin.icon";
			default -> null;
		};
	}

	private static void stripLocalOnlyFolderProperties(JsonObject root) {
		JsonArray items = root.getAsJsonArray("items");
		if (items == null) return;
		for (JsonElement element : items) {
			if (!element.isJsonObject()) continue;
			JsonObject item = element.getAsJsonObject();
			if (!"folder".equals(item.has("type") ? item.get("type").getAsString() : "")) continue;
			JsonObject properties = item.getAsJsonObject("properties");
			if (properties == null) continue;
			properties.remove("folderKeybind");
			if (properties.size() == 0) item.remove("properties");
		}
	}

	private static void stripFolderVisibility(JsonObject root) {
		JsonArray items = root.getAsJsonArray("items");
		if (items == null) return;
		for (JsonElement element : items) {
			if (!element.isJsonObject()) continue;
			JsonObject item = element.getAsJsonObject();
			if (!"folder".equals(item.has("type") ? item.get("type").getAsString() : "")) continue;
			JsonObject display = item.getAsJsonObject("display");
			if (display != null) display.remove("hidden");
		}
	}

	private static void preserveLocalFolderVisibility(WaypointManager manager, WaypointStorage.LoadResult loaded) {
		for (Waypoint incoming : loaded.waypoints()) {
			if (incoming == null || incoming.getType() != Waypoint.Type.FOLDER) continue;
			Waypoint existing = manager.getById(incoming.getId());
			incoming.setHidden(existing != null && existing.getType() == Waypoint.Type.FOLDER && existing.isHidden());
		}
	}

	private static JsonObject emptySnapshot() {
		JsonObject root = new JsonObject();
		root.addProperty("schema", "wwaypoints.dimension");
		root.addProperty("format", 10);
		root.add("items", new JsonArray());
		return root;
	}

	private static Set<String> collectContainerTree(WaypointManager manager, String folderId) {
		Set<String> result = new HashSet<>();
		if (folderId == null || folderId.isBlank()) return result;
		ArrayDeque<String> queue = new ArrayDeque<>();
		queue.add(folderId);
		while (!queue.isEmpty()) {
			String id = queue.removeFirst();
			if (!result.add(id)) continue;
			Waypoint waypoint = manager.getById(id);
			if (waypoint == null) continue;
			if (waypoint.getType() == Waypoint.Type.FOLDER) {
				FolderData data = manager.getFolderData(id);
				if (data != null) queue.addAll(data.getMemberIds());
			} else if (waypoint.getType() == Waypoint.Type.GROUP) {
				GroupData data = manager.getGroupData(id);
				if (data != null) queue.addAll(data.getMemberIds());
			}
		}
		return result;
	}

	private static void merge(
		WaypointManager manager,
		WaypointStorage.LoadResult loaded,
		Set<String> removed,
		AppearancePolicy appearancePolicy
	) {
		boolean shareAppearance = appearancePolicy != AppearancePolicy.RECIPIENT_DEFAULTS;
		Set<String> incomingIds = new HashSet<>();
		List<Waypoint> incomingWaypoints = new ArrayList<>();
		for (Waypoint waypoint : loaded.waypoints()) {
			if (waypoint == null) continue;
			incomingIds.add(waypoint.getId());
			Waypoint existing = manager.getById(waypoint.getId());
			if (existing != null && existing.getType() == waypoint.getType()) {
				overwrite(existing, waypoint, shareAppearance);
				incomingWaypoints.add(existing);
			} else {
				if (!shareAppearance) applyRecipientDefaultAppearance(waypoint);
				incomingWaypoints.add(waypoint);
			}
		}
		List<Waypoint> waypoints = new ArrayList<>();
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint != null && !removed.contains(waypoint.getId()) && !incomingIds.contains(waypoint.getId())) {
				waypoints.add(waypoint);
			}
		}
		waypoints.addAll(incomingWaypoints);
		Map<String, ClumpData> clumps = filtered(manager.getClumpsByIdInternal(), removed, incomingIds);
		Map<String, GroupData> groups = filtered(manager.getGroupsByIdInternal(), removed, incomingIds);
		Map<String, FolderData> folders = filtered(manager.getFoldersByIdInternal(), removed, incomingIds);
		clumps.putAll(loaded.clumpsById());
		groups.putAll(loaded.groupsById());
		folders.putAll(loaded.foldersById());
		manager.replaceAll(waypoints, clumps, groups, folders);
	}

	private static void overwrite(Waypoint target, Waypoint source, boolean shareAppearance) {
		String folderKeybind = target.getType() == Waypoint.Type.FOLDER ? target.getFolderNavigationKeybind() : null;
		target.setName(source.getName());
		target.setPosition(source.getPosition());
		target.setColorHsv(source.getHueDeg(), source.getSaturation(), source.getValue());
		target.setDisplayMode(source.getDisplayMode());
		if (shareAppearance || target.getType() == Waypoint.Type.FOLDER) {
			target.setIconId(source.getIconId());
			target.setLabelType(source.getLabelType());
			target.setIconLabelMode(source.getIconLabelMode());
		}
		target.setHidden(source.isHidden());
		target.setLocked(source.isLocked());
		copyIntOverride(source.hasOutlineOpacityPercentOverride(), source.getOutlineOpacityPercentOverride(),
			target::setOutlineOpacityPercentOverride, target::clearOutlineOpacityPercentOverride);
		copyIntOverride(source.hasFillOpacityPercentOverride(), source.getFillOpacityPercentOverride(),
			target::setFillOpacityPercentOverride, target::clearFillOpacityPercentOverride);
		if (source.hasOutlineThicknessOverride()) target.setOutlineThicknessOverride(source.getOutlineThicknessOverride());
		else target.clearOutlineThicknessOverride();
		if (source.hasIconScaleOverride()) target.setIconScaleOverride(source.getIconScaleOverride());
		else target.clearIconScaleOverride();
		if (source.hasShowDistanceOverride()) target.setShowDistanceOverride(source.getShowDistanceOverride());
		else target.clearShowDistanceOverride();
		if (source.hasRenderThroughWallsOverride()) target.setRenderThroughWallsOverride(source.getRenderThroughWallsOverride());
		else target.clearRenderThroughWallsOverride();
		if (source.hasLabelFadeRangeOverride()) {
			target.setLabelFadeRangeOverride(source.getLabelFadeStartBlocksOverride(), source.getLabelFadeEndBlocksOverride());
		} else target.clearLabelFadeRangeOverride();
		if (source.hasGroupCollapseDistanceOverride()) target.setGroupCollapseDistanceOverride(source.getGroupCollapseDistanceOverride());
		else target.clearGroupCollapseDistanceOverride();
		target.setAutoSupplyDrop(source.isAutoSupplyDrop());
		target.setAutoPickWaypoint(source.isAutoPickWaypoint());
		target.setDeathWaypoint(source.isDeathWaypoint());
		if (source.hasDeleteOnArrivalOverride()) target.setDeleteOnArrivalOverride(source.getDeleteOnArrivalOverride());
		else target.clearDeleteOnArrivalOverride();
		if (shareAppearance || target.getType() == Waypoint.Type.FOLDER) {
			target.setSourcePresetId(source.getSourcePresetId());
			target.setLabelComposition(source.getLabelComposition());
			target.setLabelGlobals(source.getLabelGlobals());
			target.setPendingBlockIconResolution(source.hasPendingBlockIconResolution());
		}
		target.setDynamicY(source.isDynamicY());
		target.setDynamicYOffset(source.getDynamicYOffset());
		target.setBlockModelShape(source.getBlockModelShape());
		if (target.getType() == Waypoint.Type.FOLDER) target.setFolderNavigationKeybind(folderKeybind);
	}

	private static void applyRecipientDefaultAppearance(Waypoint target) {
		if (target == null || target.getType() == Waypoint.Type.FOLDER) return;
		Waypoint defaults = new Waypoint(
			"sharing-recipient-defaults",
			target.getPosition(),
			target.getName(),
			target.getColor(),
			"minecraft:grass_block",
			false,
			target.getType()
		);
		WaypointCreationService.initializeNewWaypoint(
			target.getPosition(),
			defaults,
			null,
			WorldBlockIconService::iconIdForWorldBlock
		);
		target.setIconId(defaults.getIconId());
		target.setLabelType(defaults.getLabelType());
		target.setIconLabelMode(defaults.getIconLabelMode());
		target.setSourcePresetId(defaults.getSourcePresetId());
		target.setLabelComposition(LabelCompositions.deepCopy(defaults.getLabelComposition()));
		target.setLabelGlobals(LabelGlobals.copy(defaults.getLabelGlobals()));
		target.setPendingBlockIconResolution(defaults.hasPendingBlockIconResolution());
	}

	private static void copyIntOverride(boolean present, int value, java.util.function.IntConsumer setter, Runnable clearer) {
		if (present) setter.accept(value);
		else clearer.run();
	}

	private static <T> Map<String, T> filtered(Map<String, T> source, Set<String> removed, Set<String> incoming) {
		Map<String, T> result = new HashMap<>();
		for (Map.Entry<String, T> entry : source.entrySet()) {
			if (!removed.contains(entry.getKey()) && !incoming.contains(entry.getKey())) result.put(entry.getKey(), entry.getValue());
		}
		return result;
	}

	public enum AppearancePolicy {
		SHARE_APPEARANCE("share_appearance"),
		RECIPIENT_DEFAULTS("recipient_defaults");

		private final String wireValue;

		AppearancePolicy(String wireValue) {
			this.wireValue = wireValue;
		}

		private static AppearancePolicy fromWireValue(String value) {
			for (AppearancePolicy policy : values()) {
				if (policy.wireValue.equalsIgnoreCase(value)) return policy;
			}
			return SHARE_APPEARANCE;
		}
	}
}
