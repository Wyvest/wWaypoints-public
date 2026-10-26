package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.sharing.WaypointSharingService.Result;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Turns a local waypoint or folder into a shared folder: checks what the account may do, uploads the
 * snapshot, and records the remote id once the world and account are still the ones that asked.
 * Split out of WaypointSharingService so the service keeps room to grow; it owns no state of its own.
 */
final class SharedFolderCreator {
	private final SharingAuthService auth;
	private final SharingApiClient api;
	private final SharingStateStore state;
	private final SharedFolderItemLimits itemLimits;
	private final SharedFolderThrottledEdits folderEdits;
	private final PushRefreshSchedule resourceRefresh;
	private final LongSupplier lifecycle;

	SharedFolderCreator(SharingAuthService auth, SharingApiClient api, SharingStateStore state, SharedFolderItemLimits itemLimits,
		SharedFolderThrottledEdits folderEdits, PushRefreshSchedule resourceRefresh, LongSupplier lifecycle) {
		this.auth = auth;
		this.api = api;
		this.state = state;
		this.itemLimits = itemLimits;
		this.folderEdits = folderEdits;
		this.resourceRefresh = resourceRefresh;
		this.lifecycle = lifecycle;
	}

	void create(
		Waypoint waypoint,
		List<String> members,
		WaypointSharingCodec.AppearancePolicy appearancePolicy,
		Consumer<Result<String>> callback
	) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = WaypointSharingService.context(client);
		String token = auth.sessionToken();
		if (members != null && members.stream().anyMatch(WaypointSharingService::isLocalUsername)) {
			WaypointSharingService.complete(client, callback, Result.failure("You cannot share with yourself."));
			return;
		}
		if (!auth.snapshot().paid()) {
			WaypointSharingService.complete(client, callback, Result.failure("A paid Patreon plan is required to create shared folders."));
			return;
		}
		if (waypoint == null || context == null || token.isBlank()) {
			WaypointSharingService.complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		WaypointManager manager = WaypointsClient.waypointManager;
		if (waypoint.getType() == Waypoint.Type.FOLDER && !manager.getFolderPathForWaypoint(waypoint.getId()).isEmpty()) {
			WaypointSharingService.complete(client, callback, Result.failure("Move this folder to the top level before sharing it."));
			return;
		}
		boolean createdWrapper = waypoint.getType() != Waypoint.Type.FOLDER;
		int itemCount = SharedFolderItemLimits.count(WaypointSharingCodec.snapshotSelection(manager, List.of(waypoint), appearancePolicy));
		if (!SharedFolderItemLimits.canCreate(itemCount + (createdWrapper ? 1 : 0))) {
			WaypointSharingService.complete(client, callback, Result.failure(SharedFolderItemLimits.ERROR));
			return;
		}
		Waypoint folder = waypoint;
		if (createdWrapper) {
			folder = manager.createEmptyFolder("Shared Folder", SharedFolderDraftService.defaultColor());
			if (folder == null || !manager.addMemberToFolder(folder, waypoint)) {
				WaypointSharingService.complete(client, callback, Result.failure("Could not create the shared folder."));
				return;
			}
		}
		WaypointsClient.saveWaypoints();
		JsonObject payload = WaypointSharingCodec.snapshotFolder(manager, folder.getId(), appearancePolicy);
		SharingEditAttribution.annotateLocalChanges(payload, SharingEditAttribution.localUsername());
		String folderName = folder.getName() == null || folder.getName().isBlank() ? "Shared Folder" : folder.getName();
		Waypoint sharedFolder = folder;
		long generation = lifecycle.getAsLong();
		api.createFolder(token, context, folderName, members, payload).whenComplete((remote, error) -> {
			client.execute(() -> {
				SharingWorldContext current = WaypointSharingService.context(client);
				boolean currentLifecycle = generation == lifecycle.getAsLong() && token.equals(auth.sessionToken())
					&& current != null && context.instanceKey().equals(current.instanceKey())
					&& manager == WaypointsClient.waypointManager && manager.getById(sharedFolder.getId()) == sharedFolder;
				if (error == null && currentLifecycle) {
					itemLimits.accepted(remote.folderId(), payload);
					folderEdits.acknowledged(remote.folderId(), remote.revision(), payload);
					state.put(new SharingStateStore.FolderState(remote.folderId(), sharedFolder.getId(), remote.serverKey(), remote.worldKey(),
						remote.dimensionKey(), remote.revision(), WaypointSharingCodec.hash(payload), true));
					resourceRefresh.request(SharingLiveConnection.ALL);
				}
				if (callback != null) callback.accept(error == null && currentLifecycle
					? Result.success(folderName + " is now shared.")
					: Result.failure(error != null ? WaypointSharingService.message(error) + (createdWrapper ? " The new folder was kept locally." : "")
						: "The world or Minecraft account changed while sharing started. The folder was kept locally."));
			});
		});
	}
}
