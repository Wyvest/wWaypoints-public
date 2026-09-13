package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class WaypointSharingService {
	private static final long PRESENCE_INTERVAL_MS = 30_000L;
	private static final long PRESENCE_REUSE_MS = 32_000L;
	private static final long PLAYER_CACHE_MS = 3_000L;
	private static final long SYNC_INTERVAL_MS = 30_000L;
	private static final WaypointSharingService INSTANCE = new WaypointSharingService();
	private final SharingAuthService auth = SharingAuthService.get();
	private final SharingApiClient api = new SharingApiClient();
	private final SharingLiveConnection live = new SharingLiveConnection();
	private final SharingStateStore state = new SharingStateStore();
	private final SharingUploadSchedule uploads = new SharingUploadSchedule();
	private final SharedFolderPermissions permissions = new SharedFolderPermissions();
	private final Map<String, FolderPeople> folderPeople = new HashMap<>();
	private final Map<String, WaypointSharingCodec.AppearancePolicy> folderPolicies = new HashMap<>();
	private final Set<String> folderUpdatesPending = ConcurrentHashMap.newKeySet();
	private final Set<String> notifiedIncomingInvitations = new HashSet<>();
	private volatile List<Invitation> invitations = List.of();
	private volatile String invitationContextKey = "";
	private long nextPresenceAt;
	private long nextSyncAt;
	private int requestedRefresh;
	private long lifecycleGeneration;
	private SharingWorldContext lastContext;
	private String lastSessionToken = "";
	private boolean folderRefreshAfterUpload;
	private volatile boolean syncPending;
	private volatile CompletableFuture<Boolean> presenceFuture;
	private volatile String presenceContextKey = "";
	private volatile long presenceConfirmedAt;
	private volatile List<Player> cachedPlayers = List.of();
	private volatile String cachedPlayersContextKey = "";
	private volatile long cachedPlayersAt;

	private WaypointSharingService() {
	}

	public static WaypointSharingService get() {
		return INSTANCE;
	}

	public void onWorldJoin(Minecraft client) {
		lifecycleGeneration++;
		folderRefreshAfterUpload = false;
		folderPolicies.clear();
		permissions.clear();
		uploads.consumed();
		lastContext = null;
		syncPending = false;
		live.reset();
		requestedRefresh = 0;
		invitations = List.of();
		invitationContextKey = "";
		notifiedIncomingInvitations.clear();
		nextPresenceAt = 0L;
		nextSyncAt = 0L;
		clearPlayerDiscoveryCache();
		PartySyncService.get().onWorldJoin();
		auth.ensureValidated(() -> tick(client));
	}

	public void onWorldDisconnect() {
		String token = auth.sessionToken();
		SharingWorldContext disconnectContext = lastContext;
		if (!token.isBlank() && disconnectContext != null && disconnectContext.valid()) {
			api.disconnectPresence(token, disconnectContext).exceptionally(error -> null);
		}
		lifecycleGeneration++;
		folderRefreshAfterUpload = false;
		folderPolicies.clear();
		permissions.clear();
		uploads.consumed();
		lastContext = null;
		live.reset();
		requestedRefresh = 0;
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
		uploads.changed(System.currentTimeMillis());
		PartySyncService.get().onLocalWaypointsChanged();
	}

	public void tick(Minecraft client) {
		if (client == null || client.player == null || client.level == null) return;
		SharingWorldContext context = context(client);
		if (context == null || !context.valid()) {
			live.reset();
			return;
		}
		selectSharingContext(context);
		selectInvitationContext(context);
		auth.ensureValidated(() -> tick(client));
		SharingAuthService.Snapshot account = auth.snapshot();
		String token = auth.sessionToken();
		if (account.status() != SharingAuthService.Status.SIGNED_IN || token.isBlank()) {
			selectSharingAccount("");
			live.reset();
			PartySyncService.get().onAuthUnavailable();
			return;
		}

		selectSharingAccount(token);
		state.selectAccount(account.minecraftUsername());
		long now = System.currentTimeMillis();
		if (now >= nextPresenceAt) {
			nextPresenceAt = now + PRESENCE_INTERVAL_MS;
			ensurePresence(token, context, now, true);
		}
		if (!context.presenceKey().equals(presenceContextKey) || now - presenceConfirmedAt > PRESENCE_REUSE_MS) return;
		live.tick(token);
		int refresh = live.takeRefresh();
		requestedRefresh |= refresh & ~SharingLiveConnection.PARTY;
		if ((refresh & SharingLiveConnection.PARTY) != 0) {
			PartySyncService.get().requestSync(refresh == SharingLiveConnection.ALL);
		}
		PartySyncService.get().tick(client, context, token, live.connected());
		PartyWarpService.get().tick(client, context, token);
		if (!syncPending && now < nextSyncAt
			&& requestedRefresh == 0 && uploads.ready(now)) uploadLocalFolders(token, context);
		if (!syncPending
			&& (now >= nextSyncAt || (requestedRefresh & ~SharingLiveConnection.PARTY) != 0)) {
			syncPending = true;
			int scope = requestedRefresh;
			requestedRefresh = 0;
			if (now >= nextSyncAt) {
				scope = SharingLiveConnection.ALL;
				nextSyncAt = now + (live.connected() ? SharingLiveConnection.SAFETY_REFRESH_MS : SYNC_INTERVAL_MS);
			}
			sync(token, context, client, scope);
		}
	}

	public void loadPlayers(Consumer<Result<List<Player>>> callback) {
		loadPlayers(callback, false, false);
	}

	public void reloadPlayers(Consumer<Result<List<Player>>> callback) {
		loadPlayers(callback, true, false);
	}

	public void loadNetworkPlayers(Consumer<Result<List<Player>>> callback) { loadPlayers(callback, false, true); }

	public void reloadNetworkPlayers(Consumer<Result<List<Player>>> callback) { loadPlayers(callback, true, true); }

	private void loadPlayers(Consumer<Result<List<Player>>> callback, boolean forceRefresh, boolean network) {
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
		String contextKey = invitationContextKey(context) + (network ? "/network" : "/world");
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
			.thenCompose(ignored -> api.players(token, context, network))
			.whenComplete((players, error) -> {
				if (error == null) {
					players.forEach(player -> SharingPlayerIdentities.remember(player.username(), player.uuid()));
					List<Player> result = SharingPlayerSuggestions.merge(players, context.visiblePlayers(),
						WaypointSharingService::isLocalUsername);
					cachedPlayers = result;
					cachedPlayersContextKey = contextKey;
					cachedPlayersAt = System.currentTimeMillis();
					complete(client, callback, Result.success(result));
				} else {
					complete(client, callback, Result.failure(message(error)));
				}
			});
	}

	private CompletableFuture<Boolean> ensurePresence(String token, SharingWorldContext context, long now) {
		return ensurePresence(token, context, now, false);
	}

	private synchronized CompletableFuture<Boolean> ensurePresence(String token, SharingWorldContext context, long now,
		boolean heartbeat) {
		String contextKey = context.presenceKey();
		// Discovery may reuse an acknowledgement, but each scheduled heartbeat must
		// renew it. Otherwise the 32s reuse window skips the 30s heartbeat and stalls
		// all sharing until the next 60s attempt after the acknowledgement expires.
		if (!heartbeat && contextKey.equals(presenceContextKey) && now - presenceConfirmedAt <= PRESENCE_REUSE_MS) {
			return CompletableFuture.completedFuture(true);
		}
		if (presenceFuture != null && !presenceFuture.isDone() && contextKey.equals(presenceContextKey)) {
			return presenceFuture;
		}
		boolean contextChanged = !contextKey.equals(presenceContextKey);
		presenceContextKey = contextKey;
		CompletableFuture<Boolean> request = api.presence(token, context);
		presenceFuture = request;
		request.whenComplete((online, error) -> {
			synchronized (WaypointSharingService.this) {
				if (presenceFuture == request) {
					presenceFuture = null;
					if (error == null && Boolean.TRUE.equals(online)) {
						presenceConfirmedAt = System.currentTimeMillis();
						if (contextChanged) Minecraft.getInstance().execute(() -> {
							if (context.equals(lastContext) && token.equals(auth.sessionToken())) PartySyncService.get().requestSync(false);
						});
					}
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
		if (isLocalUsername(username)) {
			complete(client, callback, Result.failure("You cannot send waypoints to yourself."));
			return;
		}
		if (waypoints == null || waypoints.isEmpty() || context == null || token.isBlank()) {
			complete(client, callback, Result.failure("Sending is unavailable right now."));
			return;
		}
		JsonObject payload = WaypointSharingCodec.snapshotSelection(WaypointsClient.waypointManager, waypoints, appearancePolicy);
		api.sendOneTime(token, context, username, payload).whenComplete((delivery, error) -> {
			if (error == null) nextSyncAt = 0L;
			complete(client, callback, error == null
				? Result.success((waypoints.size() == 1 ? "Waypoint" : "Selection") + " sent to " + username + ".")
				: Result.failure(message(error), errorCode(error)));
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
		if (members != null && members.stream().anyMatch(WaypointSharingService::isLocalUsername)) {
			complete(client, callback, Result.failure("You cannot share with yourself."));
			return;
		}
		if (!auth.snapshot().paid()) {
			complete(client, callback, Result.failure("A paid Patreon plan is required to create shared folders."));
			return;
		}
		if (waypoint == null || context == null || token.isBlank()) {
			complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		WaypointManager manager = WaypointsClient.waypointManager;
		if (waypoint.getType() == Waypoint.Type.FOLDER && !manager.getFolderPathForWaypoint(waypoint.getId()).isEmpty()) {
			complete(client, callback, Result.failure("Move this folder to the top level before sharing it."));
			return;
		}
		boolean createdWrapper = waypoint.getType() != Waypoint.Type.FOLDER;
		Waypoint folder = waypoint;
		if (createdWrapper) {
			folder = manager.createEmptyFolder("Shared Folder", SharedFolderDraftService.defaultColor());
			if (folder == null || !manager.addMemberToFolder(folder, waypoint)) {
				complete(client, callback, Result.failure("Could not create the shared folder."));
				return;
			}
		}
		WaypointsClient.saveWaypoints();
		JsonObject payload = WaypointSharingCodec.snapshotFolder(manager, folder.getId(), appearancePolicy);
		SharingEditAttribution.annotateLocalChanges(payload, SharingEditAttribution.localUsername());
		String folderName = folder.getName() == null || folder.getName().isBlank() ? "Shared Folder" : folder.getName();
		Waypoint sharedFolder = folder;
		long generation = lifecycleGeneration;
		api.createFolder(token, context, folderName, members, payload).whenComplete((remote, error) -> {
			client.execute(() -> {
				SharingWorldContext current = context(client);
				boolean currentLifecycle = generation == lifecycleGeneration && token.equals(auth.sessionToken())
					&& current != null && context.instanceKey().equals(current.instanceKey())
					&& manager == WaypointsClient.waypointManager && manager.getById(sharedFolder.getId()) == sharedFolder;
				if (error == null && currentLifecycle) {
					state.put(new SharingStateStore.FolderState(remote.folderId(), sharedFolder.getId(), remote.serverKey(), remote.worldKey(),
						remote.dimensionKey(), remote.revision(), WaypointSharingCodec.hash(payload), true));
					nextSyncAt = 0L;
				}
				if (callback != null) callback.accept(error == null && currentLifecycle
					? Result.success(folderName + " is now shared.")
					: Result.failure(error != null ? message(error) + (createdWrapper ? " The new folder was kept locally." : "")
						: "The world or Minecraft account changed while sharing started. The folder was kept locally."));
			});
		});
	}

	public SharedFolderInfo sharedFolderFor(Waypoint waypoint) {
		if (waypoint == null) return null;
		WaypointManager manager = WaypointsClient.waypointManager;
		if (manager == null) return null;
		SharingStateStore.FolderState folder = waypoint.getType() == Waypoint.Type.FOLDER ? state.forLocalFolder(waypoint.getId()) : null;
		if (waypoint.getType() == Waypoint.Type.FOLDER) return info(folder);
		return containingSharedFolderFor(waypoint);
	}

	public SharedFolderInfo containingSharedFolderFor(Waypoint waypoint) {
		if (waypoint == null) return null;
		WaypointManager manager = WaypointsClient.waypointManager;
		if (manager == null) return null;
		SharingStateStore.FolderState folder = waypoint.getType() == Waypoint.Type.FOLDER ? state.forLocalFolder(waypoint.getId()) : null;
		List<String> path = manager.getFolderPathForWaypoint(waypoint.getId());
		for (int i = path.size() - 1; folder == null && i >= 0; i--) folder = state.forLocalFolder(path.get(i));
		return info(folder);
	}

	private static SharedFolderInfo info(SharingStateStore.FolderState folder) {
		return folder == null ? null : new SharedFolderInfo(folder.remoteId(), folder.localFolderId(), folder.owned());
	}

	public boolean isSharedFolderRoot(String localFolderId) {
		return localFolderId != null && state.forLocalFolder(localFolderId) != null;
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
		if (isLocalUsername(username)) {
			complete(client, callback, Result.failure("You cannot share with yourself."));
			return;
		}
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
			if (remote == null) {
				complete(client, callback, Result.failure("This shared folder is no longer available."));
				return;
			}
			FolderPeople people = new FolderPeople(remote.owner(), List.copyOf(remote.members()), remote.owned(),
				remote.canEdit(), remote.memberPermissions());
			Runnable finish = () -> {
				folderPeople.put(remote.folderId(), people);
				invitations = SharedFolderInvitationReconciler.withoutAcceptedMembers(invitations, folderPeople);
				if (callback != null) callback.accept(Result.success(people));
			};
			if (client != null) client.execute(finish);
			else finish.run();
		});
	}

	public void leaveFolder(SharedFolderInfo folder, Consumer<Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		if (folder == null || folder.owned() || token.isBlank()) {
			complete(client, callback, Result.failure("Only a shared-folder member can leave."));
			return;
		}
		api.leaveFolder(token, folder.remoteId()).whenComplete((ignored, error) -> {
			Runnable finish = () -> {
				if (error == null) {
					permissions.lock(WaypointsClient.waypointManager, folder.localFolderId(), true);
					permissions.remove(folder.remoteId());
					folderPeople.remove(folder.remoteId());
					folderPolicies.remove(folder.remoteId());
					folderUpdatesPending.remove(folder.remoteId());
					state.remove(folder.remoteId());
				}
				if (callback != null) callback.accept(error == null
					? Result.success("You left the shared folder. Your copy is now local.")
					: Result.failure(message(error)));
			};
			if (client != null) client.execute(finish);
			else finish.run();
		});
	}

	public void removeMember(SharedFolderInfo folder, String username, Consumer<Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		if (folder == null || !folder.owned() || token.isBlank()) {
			complete(client, callback, Result.failure("Only the folder owner can remove players."));
			return;
		}
		api.removeMember(token, folder.remoteId(), username).whenComplete((ignored, error) -> {
			Runnable finish = () -> {
				if (error == null) {
					folderPeople.computeIfPresent(folder.remoteId(), (ignoredId, current) ->
						SharedFolderPeopleUpdates.withoutMember(current, username));
					nextSyncAt = 0L;
				}
				if (callback != null) callback.accept(error == null
					? Result.success(username + " was removed.") : Result.failure(message(error)));
			};
			if (client != null) client.execute(finish);
			else finish.run();
		});
	}

	public void setFolderPermission(SharedFolderInfo folder, String username, boolean canEdit, Consumer<Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		if (folder == null || !folder.owned() || auth.sessionToken().isBlank()) {
			complete(client, callback, Result.failure("Only the folder owner can change access."));
			return;
		}
		api.setFolderPermission(auth.sessionToken(), folder.remoteId(), username, canEdit).whenComplete((ignored, error) -> {
			Runnable finish = () -> {
				if (error == null) {
					folderPeople.computeIfPresent(folder.remoteId(), (ignoredId, current) ->
						SharedFolderPeopleUpdates.withPermission(current, username, canEdit));
					nextSyncAt = 0L;
				}
				if (callback != null) callback.accept(error == null
					? Result.success(username + (canEdit ? " can now edit." : " now has view access."))
					: Result.failure(message(error)));
			};
			if (client != null) client.execute(finish);
			else finish.run();
		});
	}

	public boolean canEditFolder(SharedFolderInfo folder) {
		return folder != null && permissions.canEdit(folder.remoteId(), folder.owned());
	}

	public boolean canEditWaypoint(Waypoint waypoint) {
		SharedFolderInfo folder = containingSharedFolderFor(waypoint);
		if (folder != null && !canEditFolder(folder)) return false;
		var party = PartySyncService.get();
		var info = party.snapshot();
		return waypoint == null || !info.present() || info.canEdit()
			|| !party.transientWaypointIds().contains(waypoint.getId());
	}

	public FolderPeople folderPeopleSnapshot(SharedFolderInfo folder) {
		return folder == null ? null : folderPeople.get(folder.remoteId());
	}

	public void cloudFolders(Consumer<Result<List<CloudFolder>>> callback) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		if (token.isBlank()) {
			complete(client, callback, Result.failure("Sign in to manage your cloud folders."));
			return;
		}
		api.ownedFolders(token).whenComplete((folders, error) -> complete(client, callback,
			!token.equals(auth.sessionToken()) ? Result.failure("Your account changed. Refresh the list.")
				: error == null ? Result.success(folders) : Result.failure(message(error))));
	}

	public void stopCloudFolder(CloudFolder folder, Consumer<Result<String>> callback) {
		stopSharing(new SharedFolderInfo(folder.remoteId(), "", true), callback);
	}

	public record CloudFolder(String remoteId, String name, String serverKey, String worldKey, String dimensionKey) { }

	public List<Invitation> invitations() {
		long now = System.currentTimeMillis();
		return invitations.stream().filter(invitation -> !invitation.expired(now)).toList();
	}

	/** Refresh server-owned sharing state on the next client tick after a party invitation. */
	public void requestSync() {
		nextSyncAt = 0L;
	}

	public List<Invitation> invitations(String dimensionKey) {
		if (dimensionKey == null || dimensionKey.isBlank()) return List.of();
		long now = System.currentTimeMillis();
		return invitations.stream()
			.filter(invitation -> invitation.visibleInDimension(dimensionKey) && !invitation.expired(now))
			.toList();
	}

	public void respondToInvitation(Invitation invitation, boolean accept, Consumer<Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		if (invitation == null || token.isBlank()) {
			complete(client, callback, Result.failure("Sharing is unavailable right now."));
			return;
		}
		long generation = lifecycleGeneration;
		PartySyncService party = PartySyncService.get();
		boolean acceptingParty = accept && invitation.type() == InvitationType.PARTY;
		NativePartyCleanup.CreateAttempt attempt = acceptingParty ? party.beginInvitationAcceptance(context(client), invitation.id()) : null;
		if (acceptingParty && attempt == null) {
			complete(client, callback, Result.failure("Waiting for the previous Party Folder to close."));
			return;
		}
		api.respondInvitation(token, invitation.id(), invitation.type().apiName(), accept).whenComplete((ignored, error) -> {
			Runnable finish = () -> {
				boolean partyCurrent = attempt == null || party.finishInvitationAcceptance(attempt);
				if (!partyCurrent || generation != lifecycleGeneration || !token.equals(auth.sessionToken())) {
					if (callback != null) callback.accept(Result.failure("The party, world or Minecraft account changed while the request was pending."));
					return;
				}
				finishInvitationResponse(invitation, accept, callback, error);
			};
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

	private void sync(String token, SharingWorldContext context, Minecraft client, int scope) {
		if ((scope & SharingLiveConnection.FOLDERS) != 0 && !folderUpdatesPending.isEmpty()) {
			folderRefreshAfterUpload = true;
			scope &= ~SharingLiveConnection.FOLDERS;
		}
		long generation = lifecycleGeneration;
		String requestedContextKey = invitationContextKey(context);
		CompletableFuture<?> inbox = (scope & SharingLiveConnection.INBOX) != 0
			? api.invitations(token, context).whenComplete((pending, inboxError) -> {
			if (inboxError == null && requestedContextKey.equals(invitationContextKey)) {
				List<Invitation> nextInvitations = pending.stream().map(Invitation::fromApi).toList();
				client.execute(() -> {
					if (generation == lifecycleGeneration && token.equals(auth.sessionToken())) {
						applyInvitationSnapshot(requestedContextKey, nextInvitations);
					}
				});
			}
		}) : CompletableFuture.completedFuture(null);
		CompletableFuture<?> foldersRequest = (scope & SharingLiveConnection.FOLDERS) != 0
			? api.folders(token, context).whenComplete((folders, folderError) -> {
			if (folderError == null) client.execute(() -> {
				if (generation == lifecycleGeneration && token.equals(auth.sessionToken())) reconcileFolders(token, context, folders);
			});
		}) : CompletableFuture.completedFuture(null);
		CompletableFuture.allOf(inbox, foldersRequest).whenComplete((ignored, error) -> client.execute(() -> {
			if (generation == lifecycleGeneration) syncPending = false;
		}));
	}

	private void selectInvitationContext(SharingWorldContext context) {
		String next = invitationContextKey(context);
		if (next.equals(invitationContextKey)) return;
		invitationContextKey = next;
		invitations = List.of();
		notifiedIncomingInvitations.clear();
	}

	private void selectSharingContext(SharingWorldContext context) {
		if (context.sameLocation(lastContext)) {
			lastContext = context;
			return;
		}
		boolean partyNetworkChanged = lastContext != null && !context.sameServerNetwork(lastContext);
		if (!context.sameLocation(lastContext)) {
			lifecycleGeneration++;
			folderRefreshAfterUpload = false;
			folderPolicies.clear();
			permissions.clear();
			folderPeople.clear();
			uploads.consumed();
			syncPending = false;
			folderUpdatesPending.clear();
			nextSyncAt = 0L;
			if (partyNetworkChanged) PartySyncService.get().onWorldJoin();
		}
		lastContext = context;
		clearPlayerDiscoveryCache();
		nextPresenceAt = 0L;
	}

	private void selectSharingAccount(String token) {
		if (token.equals(lastSessionToken)) return;
		lastSessionToken = token;
		lifecycleGeneration++;
		syncPending = false;
		folderUpdatesPending.clear();
		folderRefreshAfterUpload = false;
		folderPolicies.clear();
		uploads.consumed();
		permissions.clear();
		folderPeople.clear();
		nextSyncAt = 0L;
		nextPresenceAt = 0L;
		clearPlayerDiscoveryCache();
		PartySyncService.get().onAuthUnavailable();
	}

	private void applyInvitationSnapshot(String requestedContextKey, List<Invitation> pending) {
		if (!requestedContextKey.equals(invitationContextKey)) return;
		List<Invitation> snapshot = SharedFolderInvitationReconciler.withoutAcceptedMembers(
			pending != null ? pending : List.of(), folderPeople);
		invitations = com.wwaypoints.client.hoplite.HoplitePartyIntegration.hideManagedInvitations(snapshot);
		List<Invitation> freshIncoming = SharingInvitationNotifications.markNewIncoming(
			invitations, notifiedIncomingInvitations, System.currentTimeMillis());
		SharingToastService.invitationsReceived(freshIncoming);
	}

	private static String invitationContextKey(SharingWorldContext context) {
		return context.serverKey() + "\u0000" + context.worldKey();
	}

	private void reconcileFolders(String token, SharingWorldContext context, List<SharingApiClient.SharedFolder> remoteFolders) {
		Set<String> remoteIds = new HashSet<>();
		for (SharingApiClient.SharedFolder remote : remoteFolders) {
			state.claimLegacy(remote.folderId());
			SharingPlayerIdentities.remember(remote.owner(), remote.ownerUuid(), remote.memberUuids());
			remoteIds.add(remote.folderId());
			folderPeople.put(remote.folderId(), new FolderPeople(remote.owner(), List.copyOf(remote.members()), remote.owned(),
				remote.canEdit(), remote.memberPermissions()));
			folderPolicies.put(remote.folderId(), WaypointSharingCodec.appearancePolicy(remote.folder()));
			SharingStateStore.FolderState local = state.get(remote.folderId());
			if (!sameContext(context, remote)) continue;
			boolean permissionChanged = permissions.update(remote.folderId(), remote.canEdit());
			if (local != null) permissions.lock(WaypointsClient.waypointManager, local.localFolderId(), remote.canEdit());
			if (local != null && !context.dimensionKey().equals(local.dimensionKey())) {
				String localFolderId = WaypointSharingCodec.replaceSharedFolder(WaypointsClient.waypointManager,
					WaypointsClient.waypointManager.getById(local.localFolderId()) == null ? null : local.localFolderId(), remote.folder());
				if (localFolderId != null) {
					state.put(new SharingStateStore.FolderState(remote.folderId(), localFolderId, remote.serverKey(), remote.worldKey(),
						context.dimensionKey(), remote.revision(), localFolderHash(localFolderId, remote), remote.owned()));
					WaypointsClient.saveWaypoints();
				}
				continue;
			}
			if (folderUpdatesPending.contains(remote.folderId())) {
				folderRefreshAfterUpload = true;
				continue;
			}
			if (local != null && remote.revision() < local.revision()) continue;
			if (!remote.canEdit() || permissionChanged && !remote.owned()) {
				SharedFolderPermissions.reconcile(WaypointsClient.waypointManager, state, remote, local, context.dimensionKey());
				continue;
			}
			if (local == null) {
				String localFolderId = WaypointSharingCodec.replaceSharedFolder(
					WaypointsClient.waypointManager,
					null,
					remote.folder()
				);
				if (localFolderId != null) {
					state.put(new SharingStateStore.FolderState(remote.folderId(), localFolderId, remote.serverKey(), remote.worldKey(),
						context.dimensionKey(), remote.revision(), localFolderHash(localFolderId, remote), remote.owned()));
					WaypointsClient.saveWaypoints();
					if (!remote.owned()) SharingToastService.folderInvited(remote.owner());
				}
				continue;
			}
			if (WaypointsClient.waypointManager.getById(local.localFolderId()) == null) {
				String restoredFolderId = WaypointSharingCodec.replaceSharedFolder(WaypointsClient.waypointManager, null, remote.folder());
				if (restoredFolderId != null) {
					state.put(local.withSnapshot(restoredFolderId, remote.revision(), localFolderHash(restoredFolderId, remote), remote.owned()));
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
			if (localChanged && remote.revision() == local.revision()) {
				snapshot = WaypointSharingCodec.snapshotFolderUpdate(WaypointsClient.waypointManager, local.localFolderId(), remote.owned(), snapshot);
				hash = WaypointSharingCodec.hash(snapshot);
				publishFolderUpdate(token, local, snapshot);
				continue;
			}
			if (remote.revision() > local.revision()) {
				String localFolderId = WaypointSharingCodec.replaceSharedFolder(
					WaypointsClient.waypointManager,
					local.localFolderId(),
					remote.folder()
				);
				if (localFolderId != null) {
					state.put(local.withSnapshot(localFolderId, remote.revision(), localFolderHash(localFolderId, remote), remote.owned()));
					WaypointsClient.saveWaypoints();
				}
			} else if (remote.owned() && appearancePolicy == WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS) {
				// Upgrade only after reconciling newer remote data, so changing wire policy cannot overwrite it.
				JsonObject upgraded = WaypointSharingCodec.snapshotFolderUpdate(WaypointsClient.waypointManager, local.localFolderId(), true, snapshot);
				publishFolderUpdate(token, local, upgraded);
			}
		}
		List<String> disbanded = new ArrayList<>();
		for (SharingStateStore.FolderState local : state.all()) {
			if (context.serverKey().equals(local.serverKey()) && context.worldKey().equals(local.worldKey())
				&& !remoteIds.contains(local.remoteId())) disbanded.add(local.remoteId());
		}
		state.removeAll(disbanded);
		folderPolicies.keySet().retainAll(remoteIds);
		folderPeople.keySet().retainAll(remoteIds);
		invitations = SharedFolderInvitationReconciler.withoutAcceptedMembers(invitations, folderPeople);
	}

	private void uploadLocalFolders(String token, SharingWorldContext context) {
		if (!folderUpdatesPending.isEmpty()) return;
		uploads.consumed();
		for (SharingStateStore.FolderState local : state.all()) {
			if (!permissions.canEdit(local.remoteId(), local.owned())) continue;
			if (!context.serverKey().equals(local.serverKey()) || !context.worldKey().equals(local.worldKey())
				|| !context.dimensionKey().equals(local.dimensionKey()) || local.revision() <= 0
				|| WaypointsClient.waypointManager.getById(local.localFolderId()) == null) continue;
			WaypointSharingCodec.AppearancePolicy policy = folderPolicies.get(local.remoteId());
			if (policy == null) {
				requestedRefresh |= SharingLiveConnection.FOLDERS;
				continue;
			}
			JsonObject snapshot = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, local.localFolderId(), policy);
			if (WaypointSharingCodec.hash(snapshot).equals(local.payloadHash())) continue;
			snapshot = WaypointSharingCodec.snapshotFolderUpdate(WaypointsClient.waypointManager, local.localFolderId(), local.owned(), snapshot);
			publishFolderUpdate(token, local, snapshot);
		}
	}

	private String localFolderHash(String id, SharingApiClient.SharedFolder remote) {
		permissions.lock(WaypointsClient.waypointManager, id, remote.canEdit());
		// Compare edits against the imported local representation, never raw wire JSON.
		return WaypointSharingCodec.hash(WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, id,
			WaypointSharingCodec.appearancePolicy(remote.folder())));
	}

	private void publishFolderUpdate(
		String token,
		SharingStateStore.FolderState local,
		JsonObject snapshot
	) {
		if (!permissions.canEdit(local.remoteId(), local.owned())) return;
		if (!folderUpdatesPending.add(local.remoteId())) return;
		SharingEditAttribution.annotateLocalChanges(snapshot, SharingEditAttribution.localUsername());
		String hash = WaypointSharingCodec.hash(snapshot);
		long generation = lifecycleGeneration;
		String name = folderName(local.localFolderId());
		// Compare-and-swap against the revision this local tree was actually based on.
		api.updateFolder(token, local.remoteId(), local.revision(), name, snapshot).whenComplete((revision, error) -> Minecraft.getInstance().execute(() -> {
			if (generation != lifecycleGeneration || !token.equals(auth.sessionToken())) return;
			folderUpdatesPending.remove(local.remoteId());
			if (error == null) {
				state.put(local.withSnapshot(local.localFolderId(), revision, hash, local.owned()));
			}
			if (error != null || (folderRefreshAfterUpload && folderUpdatesPending.isEmpty())) {
				folderRefreshAfterUpload = false;
				requestedRefresh |= SharingLiveConnection.FOLDERS;
			}
		}));
	}

	private String folderName(String localFolderId) {
		Waypoint folder = WaypointsClient.waypointManager.getById(localFolderId);
		return folder != null && folder.getName() != null && !folder.getName().isBlank() ? folder.getName() : "Shared Folder";
	}

	private static SharingWorldContext context(Minecraft client) {
		return SharingContextResolver.resolve(client);
	}

	private static boolean sameContext(SharingWorldContext context, SharingApiClient.SharedFolder folder) {
		return context.serverKey().equals(folder.serverKey()) && context.worldKey().equals(folder.worldKey());
	}

	public static boolean isLocalUsername(String username) {
		String local = SharingEditAttribution.localUsername();
		return username != null && !local.isBlank() && username.equalsIgnoreCase(local);
	}

	private static String message(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		if (cause instanceof SharingApiClient.SharingApiException apiError) {
			return switch (apiError.errorCode()) {
				case "cannot_share_with_self" -> "You cannot share with yourself.";
				case "recipient_restricted" -> "That player is not accepting sharing requests from you.";
				case "paid_recipient_required" -> "Free accounts can only send to paid Patreon members.";
				case "player_not_in_world", "member_not_in_world" -> "That player is no longer in this world.";
				case "paid_plan_required" -> "A paid Patreon plan is required for shared folders.";
				case "shared_folder_limit" -> "Cloud folder limit reached (10). Open Settings > Data > Cloud to stop sharing unused folders.";
				case "revision_conflict" -> "Someone else updated this folder. Syncing their latest version.";
				case "owner_required" -> "Only the folder owner can do that.";
				case "owner_must_stop_sharing" -> "The folder owner must stop sharing instead.";
				case "member_not_found" -> "You are no longer a member of that folder.";
				case "edit_permission_required" -> "You have view-only access. Syncing the owner's folder.";
				case "already_in_party" -> "You are already in a Waypoints party.";
				case "party_full" -> "That Waypoints party is full.";
				case "invitation_not_found" -> "That request was cancelled or is no longer pending.";
				default -> "The sharing service could not complete that request.";
			};
		}
		return "Could not reach the sharing service.";
	}

	private static String errorCode(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		return cause instanceof SharingApiClient.SharingApiException apiError ? apiError.errorCode() : "";
	}

	private static <T> void complete(Minecraft client, Consumer<Result<T>> callback, Result<T> result) {
		if (callback == null) return;
		if (client != null) client.execute(() -> callback.accept(result));
		else callback.accept(result);
	}

	public record Player(String username, String uuid, boolean paid, boolean canOneTimeShare) {
		private static Player fromApi(SharingApiClient.Player player) {
			return new Player(player.username(), player.uuid(), player.paid(), player.canOneTimeShare());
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
		public boolean visibleInDimension(String dimension) {
			return type != InvitationType.WAYPOINTS || dimensionKey.equals(dimension);
		}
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

	public record FolderPeople(String owner, List<String> members, boolean owned, boolean canEdit, Map<String, Boolean> memberPermissions) {
	}

	public record Result<T>(T value, String error, String errorCode) {
		public Result(T value, String error) { this(value, error, ""); }
		public static <T> Result<T> failure(String error, String code) { return new Result<>(null, error, code); }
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
