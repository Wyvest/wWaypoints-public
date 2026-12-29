package com.wwaypoints.client.sharing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.WaypointSharingSafety;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Leaving a shared folder keeps a local copy with the folder's own IDs, and joining writes over those IDs.
 * Waypoints the player kept get new IDs first, so both versions stay. An untouched copy of the same folder
 * simply becomes the shared folder again.
 */
final class SharedFolderKeptCopies {
	private static final String SUFFIX = " (my copy)";

	private SharedFolderKeptCopies() { }

	/** Returns the new name of a kept folder that would otherwise have been replaced, or null. */
	static String setAside(WaypointManager manager, SharingStateStore state, Set<String> partyIds, JsonObject incoming) {
		if (!WaypointSharingSafety.acceptsIncoming(incoming)) return null;
		String root = null;
		Set<String> kept = new HashSet<>();
		for (JsonElement element : incoming.getAsJsonArray("items")) {
			JsonObject item = element.getAsJsonObject();
			String id = text(item, "id");
			if (root == null && "folder".equals(text(item, "type"))) root = id;
			if (manager.getById(id) != null) kept.add(id);
		}
		// Trees that still sync belong to everyone in them; a new ID there would look like a deletion.
		kept.removeAll(partyIds);
		for (var folder : state.all()) {
			if (!kept.isEmpty()) kept.removeAll(WaypointSharingCodec.containerTreeIds(manager, folder.localFolderId()));
		}
		if (kept.isEmpty()) return null;
		if (kept.contains(root) && untouched(manager, state, root, incoming)) {
			kept.removeAll(WaypointSharingCodec.containerTreeIds(manager, root));
		}
		if (kept.isEmpty()) return null;
		Map<String, String> renamed = new HashMap<>();
		for (String id : kept) renamed.put(id, UUID.randomUUID().toString());
		giveNewIds(manager, renamed);
		Waypoint folder = manager.getById(renamed.get(root));
		if (folder == null || folder.getType() != Waypoint.Type.FOLDER) return null;
		String name = folder.getName() == null || folder.getName().isBlank() ? "Shared Folder" : folder.getName();
		folder.setName(name.endsWith(SUFFIX) ? name : name + SUFFIX);
		return folder.getName();
	}

	private static String text(JsonObject item, String key) {
		return item.has(key) && item.get(key).isJsonPrimitive() ? item.get(key).getAsString() : "";
	}

	private static boolean untouched(WaypointManager manager, SharingStateStore state, String root, JsonObject incoming) {
		JsonObject tree = WaypointSharingCodec.snapshotFolder(manager, root, WaypointSharingCodec.appearancePolicy(incoming));
		if (state.unchangedSinceSync(root, WaypointSharingCodec.hash(tree))) return true;
		JsonObject cloud = WaypointSharingCodec.importedSnapshot(incoming);
		return cloud != null && SharingWireJson.sameItems(tree, cloud);
	}

	private static void giveNewIds(WaypointManager manager, Map<String, String> renamed) {
		List<Waypoint> waypoints = new ArrayList<>();
		for (Waypoint waypoint : manager.getWaypoints()) {
			String id = renamed.get(waypoint.getId());
			waypoints.add(id == null ? waypoint : new Waypoint(id, waypoint));
		}
		Map<String, ClumpData> clumps = new HashMap<>(manager.getClumpsByIdInternal());
		Map<String, GroupData> groups = new HashMap<>();
		manager.getGroupsByIdInternal().forEach((id, data) -> {
			GroupData copy = new GroupData(renamed.getOrDefault(id, id));
			data.getMemberIds().forEach(member -> copy.addMember(renamed.getOrDefault(member, member)));
			groups.put(copy.getId(), copy);
		});
		Map<String, FolderData> folders = new HashMap<>();
		manager.getFoldersByIdInternal().forEach((id, data) -> {
			FolderData copy = new FolderData(renamed.getOrDefault(id, id));
			data.getMemberIds().forEach(member -> copy.addMember(renamed.getOrDefault(member, member)));
			folders.put(copy.getId(), copy);
		});
		renamed.forEach((id, next) -> {
			ClumpData source = clumps.remove(id);
			if (source == null) return;
			ClumpData copy = new ClumpData(next);
			copy.setOpen(source.isOpen());
			source.getMembersByPos().values().forEach(copy::putMember);
			clumps.put(next, copy);
		});
		manager.replaceAll(waypoints, clumps, groups, folders);
	}
}
