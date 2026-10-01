package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.HashSet;
import java.util.Collection;

/** Owns dirty-root selection and the durable-folder dispatch budget. */
final class SharedFolderUploadWork {
	static final int MAX_IN_FLIGHT = 2;
	private static final Gson GSON = new Gson();
	final SharedFolderDirtyTracker dirty = new SharedFolderDirtyTracker();
	static boolean canDispatch(int active) { return active < MAX_IN_FLIGHT; }

	static String name(String localId) {
		var folder = WaypointsClient.waypointManager.getById(localId);
		return folder != null && folder.getName() != null && !folder.getName().isBlank() ? folder.getName() : "Shared Folder";
	}

	static void preserve(SharingWorldContext context, Collection<SharingStateStore.FolderState> folders,
		SharedFolderPermissions permissions, SharedFolderThrottledEdits edits) {
		for (var folder : folders) {
			if (context != null && context.serverKey().equals(folder.serverKey()) && context.worldKey().equals(folder.worldKey())
				&& context.dimensionKey().equals(folder.dimensionKey()) && permissions.canEdit(folder.remoteId(), folder.owned()))
				edits.throttled(folder.remoteId());
		}
	}

	void saved(JsonObject root, Collection<SharingStateStore.FolderState> folders, SharingWorldContext context) {
		if (context == null) { dirty.unknown(); return; }
		var roots = new HashSet<String>();
		for (var folder : folders) {
			if (folder.serverKey().equals(context.serverKey()) && folder.worldKey().equals(context.worldKey())
				&& folder.dimensionKey().equals(context.dimensionKey())) roots.add(folder.localFolderId());
		}
		if (roots.isEmpty()) { dirty.clear(); return; }
		// Inherited block defaults and referenced presets can change without changing a persisted item.
		JsonObject appearance = new JsonObject();
		appearance.add("config", GSON.toJsonTree(WaypointsClient.getConfig()));
		appearance.add("presets", GSON.toJsonTree(LabelPresetStore.myPresets()));
		dirty.observe(root, roots, appearance);
	}
}
