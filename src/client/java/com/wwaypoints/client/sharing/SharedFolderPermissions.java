package com.wwaypoints.client.sharing;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import java.util.HashMap;
import java.util.Map;

/** Session-only access state: saved bindings never grant editing permission. */
final class SharedFolderPermissions {
	private final Map<String, Boolean> access = new HashMap<>();
	void clear() { access.clear(); }
	void remove(String id) { access.remove(id); }
	/** Whether the backend has answered for this folder since the player joined. */
	boolean known(String id) { return access.containsKey(id); }
	boolean canEdit(String id, boolean owned) { return owned || Boolean.TRUE.equals(access.get(id)); }
	boolean update(String id, boolean canEdit) { return !Boolean.valueOf(canEdit).equals(access.put(id, canEdit)); }
	void lock(WaypointManager manager, String id, boolean canEdit) {
		var folder = manager.getById(id);
		if (folder != null) folder.setLocked(false);
	}

	static void reconcile(WaypointManager manager, SharingStateStore state, SharingApiClient.SharedFolder remote,
		SharingStateStore.FolderState local, String materializedDimension) {
		String id = local != null ? local.localFolderId() : null;
		var policy = WaypointSharingCodec.appearancePolicy(remote.folder());
		String localHash = id != null && manager.getById(id) != null
			? WaypointSharingCodec.hash(WaypointSharingCodec.snapshotFolder(manager, id, policy)) : "";
		var currentFolder = id != null ? manager.getById(id) : null;
		if (currentFolder != null) currentFolder.setLocked(false);
		if (local != null && remote.revision() == local.revision() && localHash.equals(local.payloadHash())) return;
		if (local == null || remote.revision() != local.revision() || !localHash.equals(local.payloadHash())) {
			id = WaypointSharingCodec.replaceSharedFolder(manager, id, remote.folder());
			if (id == null) return;
		}
		var folder = manager.getById(id);
		if (folder != null) folder.setLocked(false);
		String hash = WaypointSharingCodec.hash(WaypointSharingCodec.snapshotFolder(manager, id, policy));
		state.put(new SharingStateStore.FolderState(remote.folderId(), id, remote.serverKey(), remote.worldKey(),
			materializedDimension, remote.revision(), hash, remote.owned()));
		WaypointsClient.saveWaypoints();
	}
}
