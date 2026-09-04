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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class WaypointSharingService {
	private static final long PRESENCE_INTERVAL_MS = 10_000L;
	private static final long PRESENCE_REUSE_MS = 12_000L;
	private static final long PLAYER_CACHE_MS = 3_000L;
	private static final long SYNC_INTERVAL_MS = 4_000L;
	private static final WaypointSharingService INSTANCE = new WaypointSharingService();
	private final SharingAuthService auth = SharingAuthService.get();
	private final SharingApiClient api = new SharingApiClient();
	private final SharingStateStore state = new SharingStateStore();
	private final Set<String> folderUpdatesPending = ConcurrentHashMap.newKeySet();
	private final Set<String> notifiedIncomingInvitations = new HashSet<>();
	private volatile List<Invitation> invitations = List.of();
	private volatile String invitationContextKey = "";
	private long nextPresenceAt;
	private long nextSyncAt;
	private volatile boolean syncPending;
	private volatile CompletableFuture<Boolean> presenceFuture;
	private volatile String presenceContextKey = "";
	private volatile long presenceConfirmedAt;
	private volatile List<Player> cachedPlayers = List.of();
	private volatile String cachedPlayersContextKey = "";
	private volatile long cachedPlayersAt;
	private boolean freeFoldersDisbanded;

	private WaypointSharingService() {
	}

	public static WaypointSharingService get() {
		return INSTANCE;
	}

	public void onWorldJoin(Minecraft client) {
		invitations = List.of();
		invitationContextKey = "";
		notifiedIncomingInvitations.clear();
		nextPresenceAt = 0L;
		nextSyncAt = 0L;
		clearPlayerDiscoveryCache();
		freeFoldersDisbanded = false;
		PartySyncService.get().onWorldJoin();
		auth.ensureValidated(() -> tick(client));
	}

	public void onWorldDisconnect() {
		presenceFuture = null;
		syncPending = false;
		folderUpdatesPending.clear();
		invitations = List.of();
		invitationContextKey = "";
		notifiedIncomingInvitations.clear();
		clearPlayerDiscoveryCache();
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
		selectInvitationContext(context);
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
		if (now >= nextPresenceAt) {
			nextPresenceAt = now + PRESENCE_INTERVAL_MS;
			ensurePresence(token, context, now);
		}
		if (!syncPending && now >= nextSyncAt) {
			syncPending = true;
			nextSyncAt = now + SYNC_INTERVAL_MS;
			sync(token, context, client);
		}
	}

	public void loadPlayers(Consumer<Result<List<Player>>> callback) {
		loadPlayers(callback, false);
	}

	public void reloadPlayers(Consumer<Result<List<Player>>> callback) {
		loadPlayers(callback, true);
	}

	private void loadPlayers(Consumer<Result<List<Player>>> callback, boolean forceRefresh) {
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
		String contextKey = invitationContextKey(context);
		long now = System.currentTimeMillis();
		if (!forceRefresh && contextKey.equals(cachedPlayersContextKey) && now - cachedPlayersAt <= PLAYER_CACHE_MS) {
			complete(client, callback, Result.success(cachedPlayers));
			return;
		}
		if (forceRefresh) {
			presenceConfirmedAt = 0L;
			cachedPlayersAt = 0L;
		}
		ensurePresence(token, context, now)
			.thenCompose(ignored -> api.players(token, context))
			.whenComplete((players, error) -> {
				if (error == null) {
					List<Player> result = players.stream().map(Player::fromApi).toList();
					cachedPlayers = result;
					cachedPlayersContextKey = contextKey;
					cachedPlayersAt = System.currentTimeMillis();
					complete(client, callback, Result.success(result));
				} else {
					complete(client, callback, Result.failure(message(error)));
				}
			});
	}

	private synchronized CompletableFuture<Boolean> ensurePresence(String token, SharingWorldContext context, long now) {
		String contextKey = invitationContextKey(context);
		if (contextKey.equals(presenceContextKey) && now - presenceConfirmedAt <= PRESENCE_REUSE_MS) {
			return CompletableFuture.completedFuture(true);
		}
		if (presenceFuture != null && !presenceFuture.isDone() && contextKey.equals(presenceContextKey)) {
			return presenceFuture;
		}
		presenceContextKey = contextKey;
		CompletableFuture<Boolean> request = api.presence(token, context);
		presenceFuture = request;
		request.whenComplete((online, error) -> {
			synchronized (WaypointSharingService.this) {
				if (presenceFuture == request) {
					presenceFuture = null;
					if (error == null && Boolean.TRUE.equals(online)) presenceConfirmedAt = System.currentTimeMillis();
				}
			}
		});
		return request;
	}

	private void clearPlayerDiscoveryCache() {
		presenceFuture = null;
		presenceContextKey = "";
		presenceConfirmedAt = 0L;
		cachedPlayers = List.of();
		cachedPlayersContextKey = "";
		cachedPlayersAt = 0L;
	}

	public void sendOneTime(
		Waypoint waypoint,
		String username,
		WaypointSharingCodec.AppearancePolicy appearancePolicy,
		Consumer<Result<String>> callback
	) {
		sendOneTime(waypoint != null ? List.of(waypoint) : List.of(), username, appearancePolicy, callback);
	}

	public void sendOneTime(
		List<Waypoint> waypoints,
		String username,
		WaypointSharingCodec.AppearancePolicy appearancePolicy,
		Consumer<Result<String>> callback
	) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = context(client);
		String token = auth.sessionToken();
		if (waypoints == null || waypoints.isEmpty() || context == null || token.isBlank()) {
			complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		JsonObject payload = WaypointSharingCodec.snapshotSelection(WaypointsClient.waypointManager, waypoints, appearancePolicy);
		api.sendOneTime(token, context, username, payload).whenComplete((delivery, error) -> {
			if (error == null) nextSyncAt = 0L;
			complete(client, callback, error == null
				? Result.success((waypoints.size() == 1 ? "Waypoint" : "Selection") + " sent to " + username + ".")
				: Result.failure(message(error)));
		});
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
				nextSyncAt = 0L;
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
		api.invite(token, context, folder.remoteId(), username).whenComplete((ignored, error) -> {
			if (error == null) nextSyncAt = 0L;
			complete(client, callback, error == null ? Result.success(username + " was invited.") : Result.failure(message(error)));
		});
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

	public List<Invitation> invitations() {
		long now = System.currentTimeMillis();
		return invitations.stream().filter(invitation -> !invitation.expired(now)).toList();
	}

	public List<Invitation> invitations(String dimensionKey) {
		if (dimensionKey == null || dimensionKey.isBlank()) return List.of();
		long now = System.currentTimeMillis();
		return invitations.stream()
			.filter(invitation -> dimensionKey.equals(invitation.dimensionKey()) && !invitation.expired(now))
			.toList();
	}

	public void respondToInvitation(Invitation invitation, boolean accept, Consumer<Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		if (invitation == null || token.isBlank()) {
			complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		api.respondInvitation(token, invitation.id(), invitation.type().apiName(), accept).whenComplete((ignored, error) -> {
			Runnable finish = () -> finishInvitationResponse(invitation, accept, callback, error);
			if (client != null) client.execute(finish);
			else finish.run();
		});
	}

	private void finishInvitationResponse(Invitation invitation, boolean accept, Consumer<Result<String>> callback, Throwable error) {
		if (error != null) {
			if (callback != null) callback.accept(Result.failure(message(error)));
			return;
		}
		if (accept && invitation.type() == InvitationType.WAYPOINTS) {
			Waypoint imported = WaypointSharingCodec.importOneTime(
				WaypointsClient.waypointManager, invitation.payload(), invitation.id());
			if (imported == null) {
				if (callback != null) callback.accept(Result.failure("Those waypoints could not be imported."));
				return;
			}
			WaypointsClient.saveWaypoints();
		}
		invitations = invitations.stream().filter(value -> !sameInvitation(value, invitation)).toList();
		nextSyncAt = 0L;
		if (callback != null) callback.accept(Result.success("Invitation " + (accept ? "accepted" : "declined") + "."));
	}

	public void cancelInvitation(Invitation invitation, Consumer<Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		if (invitation == null || invitation.incoming() || token.isBlank()) {
			complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		api.cancelInvitation(token, invitation.id(), invitation.type().apiName(), invitation.recipient()).whenComplete((ignored, error) -> {
			Runnable finish = () -> {
				if (error == null) {
					invitations = invitations.stream().filter(value -> !sameInvitation(value, invitation)).toList();
					nextSyncAt = 0L;
				}
				if (callback != null) callback.accept(error == null ? Result.success("Request cancelled.") : Result.failure(message(error)));
			};
			if (client != null) client.execute(finish);
			else finish.run();
		});
	}

	private static boolean sameInvitation(Invitation left, Invitation right) {
		return left.id().equals(right.id()) && left.type() == right.type()
			&& left.direction() == right.direction() && left.recipient().equalsIgnoreCase(right.recipient());
	}

	private void sync(String token, SharingWorldContext context, Minecraft client) {
		String requestedContextKey = invitationContextKey(context);
		api.invitations(token, context).whenComplete((pending, inboxError) -> {
			if (inboxError == null && requestedContextKey.equals(invitationContextKey)) {
				List<Invitation> nextInvitations = pending.stream().map(Invitation::fromApi).toList();
				client.execute(() -> applyInvitationSnapshot(requestedContextKey, nextInvitations));
			}
		});
		api.folders(token, context).whenComplete((folders, folderError) -> {
			if (folderError == null) client.execute(() -> reconcileFolders(token, context, folders));
			syncPending = false;
		});
	}

	private void selectInvitationContext(SharingWorldContext context) {
		String next = invitationContextKey(context);
		if (next.equals(invitationContextKey)) return;
		invitationContextKey = next;
		invitations = List.of();
		notifiedIncomingInvitations.clear();
	}

	private void applyInvitationSnapshot(String requestedContextKey, List<Invitation> pending) {
		if (!requestedContextKey.equals(invitationContextKey)) return;
		List<Invitation> snapshot = pending != null ? List.copyOf(pending) : List.of();
		invitations = snapshot;
		List<Invitation> freshIncoming = SharingInvitationNotifications.markNewIncoming(
			snapshot, notifiedIncomingInvitations, System.currentTimeMillis());
		SharingToastService.invitationsReceived(freshIncoming);
	}

	private static String invitationContextKey(SharingWorldContext context) {
		return context.serverKey() + "\u0000" + context.worldKey();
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
				case "already_in_party" -> "You are already in a Waypoints party.";
				case "party_full" -> "That Waypoints party is full.";
				case "invitation_not_found" -> "That request was cancelled or is no longer pending.";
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

	public enum InvitationType {
		WAYPOINTS("waypoints"), SHARED_FOLDER("shared_folder"), PARTY("party");

		private final String apiName;
		InvitationType(String apiName) { this.apiName = apiName; }
		String apiName() { return apiName; }
		static InvitationType fromApi(String value) {
			for (InvitationType type : values()) if (type.apiName.equals(value)) return type;
			return WAYPOINTS;
		}
	}

	public enum InvitationDirection { INCOMING, OUTGOING }

	public record Invitation(String id, InvitationType type, InvitationDirection direction, String sender, String recipient,
		String senderUuid, String name, String dimensionKey, long expiresAtEpochMs, JsonObject payload) {
		public boolean incoming() { return direction == InvitationDirection.INCOMING; }
		public boolean expired(long nowEpochMs) { return expiresAtEpochMs > 0L && nowEpochMs >= expiresAtEpochMs; }
		public long secondsRemaining(long nowEpochMs) {
			if (expiresAtEpochMs <= 0L) return 0L;
			return Math.max(0L, (expiresAtEpochMs - nowEpochMs + 999L) / 1000L);
		}
		private static Invitation fromApi(SharingApiClient.Invitation value) {
			InvitationDirection direction = "outgoing".equalsIgnoreCase(value.direction())
				? InvitationDirection.OUTGOING : InvitationDirection.INCOMING;
			return new Invitation(value.invitationId(), InvitationType.fromApi(value.kind()), direction, value.sender(),
				value.recipient(), value.senderUuid(), value.name(), value.dimensionKey(), value.expiresAtEpochMs(), value.payload());
		}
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
