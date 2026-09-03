package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class WaypointSharingService {
	private static final long PRESENCE_INTERVAL_MS = 10_000L;
	private static final long SYNC_INTERVAL_MS = 4_000L;
	private static final WaypointSharingService INSTANCE = new WaypointSharingService();
	private final SharingAuthService auth = SharingAuthService.get();
	private final SharingApiClient api = new SharingApiClient();
	private final SharingStateStore state = new SharingStateStore();
	private final Set<String> folderUpdatesPending = ConcurrentHashMap.newKeySet();
	private long nextPresenceAt;
	private long nextSyncAt;
	private volatile boolean presencePending;
	private volatile boolean syncPending;
	private boolean freeFoldersDisbanded;

	private WaypointSharingService() {
	}

	public static WaypointSharingService get() {
		return INSTANCE;
	}

	public void onWorldJoin(Minecraft client) {
		nextPresenceAt = 0L;
		nextSyncAt = 0L;
		freeFoldersDisbanded = false;
		PartySyncService.get().onWorldJoin();
		auth.ensureValidated(() -> tick(client));
	}

	public void onWorldDisconnect() {
		presencePending = false;
		syncPending = false;
		folderUpdatesPending.clear();
		PartySyncService.get().onWorldDisconnect();
		SharingContextResolver.reset();
	}

	public void onLocalWaypointsChanged() {
		nextSyncAt = 0L;
		PartySyncService.get().onLocalWaypointsChanged();
	}

	public void tick(Minecraft client) {
		if (client == null || client.player == null || client.level == null) return;
		SharingWorldContext context = context(client);
		if (context == null || !context.valid()) return;
		auth.ensureValidated(() -> tick(client));
		SharingAuthService.Snapshot account = auth.snapshot();
		String token = auth.sessionToken();
		if (account.status() != SharingAuthService.Status.SIGNED_IN || token.isBlank()) {
			PartySyncService.get().onAuthUnavailable();
			return;
		}

		if (!account.paid() && !freeFoldersDisbanded) {
			freeFoldersDisbanded = true;
			localizeOwnedFolders();
			api.disbandOwned(token).exceptionally(error -> null);
		}
		if (account.paid()) freeFoldersDisbanded = false;
		PartySyncService.get().tick(client, context, token);
		long now = System.currentTimeMillis();
		if (!presencePending && now >= nextPresenceAt) {
			presencePending = true;
			nextPresenceAt = now + PRESENCE_INTERVAL_MS;
			api.presence(token, context).whenComplete((ignored, error) -> presencePending = false);
		}
		if (!syncPending && now >= nextSyncAt) {
			syncPending = true;
			nextSyncAt = now + SYNC_INTERVAL_MS;
			sync(token, context, client);
		}
	}

	public void loadPlayers(Consumer<Result<List<Player>>> callback) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = context(client);
		String token = auth.sessionToken();
		if (token.isBlank() || auth.snapshot().status() != SharingAuthService.Status.SIGNED_IN) {
			complete(client, callback, Result.failure("Minecraft account verification is required before sharing."));
			return;
		}
		if (context == null) {
			complete(client, callback, Result.failure(SharingContextResolver.unavailableMessage(client)));
			return;
		}
		api.presence(token, context)
			.thenCompose(ignored -> api.players(token, context))
			.whenComplete((players, error) -> complete(client, callback,
				error == null ? Result.success(players.stream().map(Player::fromApi).toList()) : Result.failure(message(error))));
	}

	public void sendOneTime(
		Waypoint waypoint,
		String username,
		WaypointSharingCodec.AppearancePolicy appearancePolicy,
		Consumer<Result<String>> callback
	) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = context(client);
		String token = auth.sessionToken();
		if (waypoint == null || context == null || token.isBlank()) {
			complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		JsonObject payload = WaypointSharingCodec.snapshotWaypoint(WaypointsClient.waypointManager, waypoint, appearancePolicy);
		api.sendOneTime(token, context, username, payload).whenComplete((delivery, error) -> complete(client, callback,
			error == null ? Result.success("Waypoint sent to " + username + ".") : Result.failure(message(error))));
	}

	public void createSharedFolder(
		Waypoint waypoint,
		List<String> members,
		WaypointSharingCodec.AppearancePolicy appearancePolicy,
		Consumer<Result<String>> callback
	) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = context(client);
		String token = auth.sessionToken();
		if (!auth.snapshot().paid()) {
			complete(client, callback, Result.failure("A paid Patreon plan is required to create shared folders."));
			return;
		}
		if (waypoint == null || context == null || token.isBlank()) {
			complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		WaypointManager manager = WaypointsClient.waypointManager;
		boolean createdWrapper = waypoint.getType() != Waypoint.Type.FOLDER;
		Waypoint folder = waypoint;
		if (createdWrapper) {
			folder = manager.createEmptyFolder("Shared Folder", waypoint.getColor());
			if (folder == null || !manager.addMemberToFolder(folder, waypoint)) {
				complete(client, callback, Result.failure("Could not create the shared folder."));
				return;
			}
		}
		WaypointsClient.saveWaypoints();
		JsonObject payload = WaypointSharingCodec.snapshotFolder(manager, folder.getId(), appearancePolicy);
		String folderName = folder.getName() == null || folder.getName().isBlank() ? "Shared Folder" : folder.getName();
		Waypoint sharedFolder = folder;
		api.createFolder(token, context, folderName, members, payload).whenComplete((remote, error) -> {
			if (error == null) {
				state.put(new SharingStateStore.FolderState(remote.folderId(), sharedFolder.getId(), remote.serverKey(), remote.worldKey(),
					remote.dimensionKey(), remote.revision(), WaypointSharingCodec.hash(payload), true));
			}
			complete(client, callback, error == null
				? Result.success(folderName + " is now shared.")
				: Result.failure(message(error) + (createdWrapper ? " The new folder was kept locally." : "")));
		});
	}

	public SharedFolderInfo sharedFolderFor(Waypoint waypoint) {
		if (waypoint == null) return null;
		WaypointManager manager = WaypointsClient.waypointManager;
		String folderId = waypoint.getType() == Waypoint.Type.FOLDER ? waypoint.getId() : manager.getFolderIdForWaypoint(waypoint.getId());
		SharingStateStore.FolderState folder = state.forLocalFolder(folderId);
		return folder == null ? null : new SharedFolderInfo(folder.remoteId(), folder.localFolderId(), folder.owned());
	}

	public void stopSharing(SharedFolderInfo folder, Consumer<Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		if (folder == null || !folder.owned() || token.isBlank()) {
			complete(client, callback, Result.failure("Only the folder owner can stop sharing."));
			return;
		}
		api.stop(token, folder.remoteId()).whenComplete((ignored, error) -> {
			if (error == null) state.remove(folder.remoteId());
			complete(client, callback, error == null ? Result.success("Sharing stopped. The folder is now local.") : Result.failure(message(error)));
		});
	}

	public void invite(SharedFolderInfo folder, String username, Consumer<Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = context(client);
		String token = auth.sessionToken();
		if (folder == null || context == null || token.isBlank()) {
			complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		api.invite(token, context, folder.remoteId(), username).whenComplete((ignored, error) -> complete(client, callback,
			error == null ? Result.success(username + " was invited.") : Result.failure(message(error))));
	}

	public void loadFolderPeople(SharedFolderInfo folder, Consumer<Result<FolderPeople>> callback) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = context(client);
		String token = auth.sessionToken();
		if (folder == null || context == null || token.isBlank()) {
			complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		api.folders(token, context).whenComplete((folders, error) -> {
			if (error != null) {
				complete(client, callback, Result.failure(message(error)));
				return;
			}
			SharingApiClient.SharedFolder remote = folders.stream()
				.filter(value -> value.folderId().equals(folder.remoteId()))
				.findFirst()
				.orElse(null);
			complete(client, callback, remote == null
				? Result.failure("This shared folder is no longer available.")
				: Result.success(new FolderPeople(remote.owner(), List.copyOf(remote.members()), remote.owned())));
		});
	}

	public void removeMember(SharedFolderInfo folder, String username, Consumer<Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		if (folder == null || !folder.owned() || token.isBlank()) {
			complete(client, callback, Result.failure("Only the folder owner can remove players."));
			return;
		}
		api.removeMember(token, folder.remoteId(), username).whenComplete((ignored, error) -> complete(client, callback,
			error == null ? Result.success(username + " was removed.") : Result.failure(message(error))));
	}

	private void sync(String token, SharingWorldContext context, Minecraft client) {
		api.inbox(token, context).whenComplete((deliveries, inboxError) -> {
			if (inboxError == null) client.execute(() -> importDeliveries(token, context, deliveries));
		});
		api.folders(token, context).whenComplete((folders, folderError) -> {
			if (folderError == null) client.execute(() -> reconcileFolders(token, context, folders));
			syncPending = false;
		});
	}

	private void importDeliveries(String token, SharingWorldContext context, List<SharingApiClient.OneTimeDelivery> deliveries) {
		for (SharingApiClient.OneTimeDelivery delivery : deliveries) {
			if (!context.dimensionKey().equals(delivery.dimensionKey())) continue;
			Waypoint imported = WaypointSharingCodec.importOneTime(WaypointsClient.waypointManager, delivery.waypoint(), delivery.deliveryId());
			if (imported == null) continue;
			WaypointsClient.saveWaypoints();
			api.acknowledge(token, delivery.deliveryId()).exceptionally(error -> null);
			SharingToastService.waypointReceived(delivery.sender());
		}
	}

	private void reconcileFolders(String token, SharingWorldContext context, List<SharingApiClient.SharedFolder> remoteFolders) {
		Set<String> remoteIds = new HashSet<>();
		for (SharingApiClient.SharedFolder remote : remoteFolders) {
			remoteIds.add(remote.folderId());
			SharingStateStore.FolderState local = state.get(remote.folderId());
			if (!sameContext(context, remote)) continue;
			if (local == null) {
				String localFolderId = WaypointSharingCodec.replaceSharedFolder(
					WaypointsClient.waypointManager,
					null,
					remote.folder()
				);
				if (localFolderId != null) {
					state.put(new SharingStateStore.FolderState(remote.folderId(), localFolderId, remote.serverKey(), remote.worldKey(),
						remote.dimensionKey(), remote.revision(), WaypointSharingCodec.hash(remote.folder()), remote.owned()));
					WaypointsClient.saveWaypoints();
					if (!remote.owned()) SharingToastService.folderInvited(remote.owner());
				}
				continue;
			}
			if (WaypointsClient.waypointManager.getById(local.localFolderId()) == null) {
				String restoredFolderId = WaypointSharingCodec.replaceSharedFolder(WaypointsClient.waypointManager, null, remote.folder());
				if (restoredFolderId != null) {
					state.put(local.withSnapshot(restoredFolderId, remote.revision(), WaypointSharingCodec.hash(remote.folder()), remote.owned()));
					WaypointsClient.saveWaypoints();
				}
				continue;
			}
			WaypointSharingCodec.AppearancePolicy appearancePolicy = WaypointSharingCodec.appearancePolicy(remote.folder());
			JsonObject snapshot = WaypointSharingCodec.snapshotFolder(
				WaypointsClient.waypointManager,
				local.localFolderId(),
				appearancePolicy
			);
			String hash = WaypointSharingCodec.hash(snapshot);
			boolean localChanged = !hash.equals(local.payloadHash());
			if (localChanged) {
				publishFolderUpdate(token, remote, local, snapshot, hash);
				continue;
			}
			String remoteHash = WaypointSharingCodec.hash(remote.folder());
			if (remote.revision() > local.revision() || !remoteHash.equals(local.payloadHash())) {
				String localFolderId = WaypointSharingCodec.replaceSharedFolder(
					WaypointsClient.waypointManager,
					local.localFolderId(),
					remote.folder()
				);
				if (localFolderId != null) {
					state.put(local.withSnapshot(localFolderId, remote.revision(), remoteHash, remote.owned()));
					WaypointsClient.saveWaypoints();
				}
			}
		}
		List<String> disbanded = new ArrayList<>();
		for (SharingStateStore.FolderState local : state.all()) {
			if (context.serverKey().equals(local.serverKey()) && !remoteIds.contains(local.remoteId())) disbanded.add(local.remoteId());
		}
		state.removeAll(disbanded);
	}

	private void publishFolderUpdate(
		String token,
		SharingApiClient.SharedFolder remote,
		SharingStateStore.FolderState local,
		JsonObject snapshot,
		String hash
	) {
		if (!folderUpdatesPending.add(remote.folderId())) return;
		String name = folderName(local.localFolderId());
		api.updateFolder(token, remote.folderId(), remote.revision(), name, snapshot).whenComplete((revision, error) -> {
			folderUpdatesPending.remove(remote.folderId());
			if (error == null) {
				state.put(local.withSnapshot(local.localFolderId(), revision, hash, remote.owned()));
				nextSyncAt = 0L;
			}
		});
	}

	private String folderName(String localFolderId) {
		Waypoint folder = WaypointsClient.waypointManager.getById(localFolderId);
		return folder != null && folder.getName() != null && !folder.getName().isBlank() ? folder.getName() : "Shared Folder";
	}

	private void localizeOwnedFolders() {
		List<String> owned = state.all().stream().filter(SharingStateStore.FolderState::owned).map(SharingStateStore.FolderState::remoteId).toList();
		state.removeAll(owned);
	}

	private static SharingWorldContext context(Minecraft client) {
		return SharingContextResolver.resolve(client);
	}

	private static boolean sameContext(SharingWorldContext context, SharingApiClient.SharedFolder folder) {
		return context.serverKey().equals(folder.serverKey()) && context.worldKey().equals(folder.worldKey())
			&& context.dimensionKey().equals(folder.dimensionKey());
	}

	private static String message(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		if (cause instanceof SharingApiClient.SharingApiException apiError) {
			return switch (apiError.errorCode()) {
				case "paid_recipient_required" -> "Free accounts can only send to paid Patreon members.";
				case "player_not_in_world", "member_not_in_world" -> "That player is no longer in this world.";
				case "paid_plan_required" -> "A paid Patreon plan is required for shared folders.";
				case "shared_folder_limit" -> "You already own the global maximum of 10 shared folders.";
				case "revision_conflict" -> "Someone else updated this folder. Syncing their latest version.";
				case "owner_required" -> "Only the folder owner can do that.";
				default -> "The sharing service could not complete that request.";
			};
		}
		return "Could not reach the sharing service.";
	}

	private static <T> void complete(Minecraft client, Consumer<Result<T>> callback, Result<T> result) {
		if (callback == null) return;
		if (client != null) client.execute(() -> callback.accept(result));
		else callback.accept(result);
	}

	public record Player(String username, boolean paid, boolean canOneTimeShare) {
		private static Player fromApi(SharingApiClient.Player player) {
			return new Player(player.username(), player.paid(), player.canOneTimeShare());
		}
	}

	public record SharedFolderInfo(String remoteId, String localFolderId, boolean owned) {
	}

	public record FolderPeople(String owner, List<String> members, boolean owned) {
	}

	public record Result<T>(T value, String error) {
		public static <T> Result<T> success(T value) {
			return new Result<>(value, null);
		}

		public static <T> Result<T> failure(String error) {
			return new Result<>(null, error);
		}

		public boolean successful() {
			return error == null;
		}
	}
}
