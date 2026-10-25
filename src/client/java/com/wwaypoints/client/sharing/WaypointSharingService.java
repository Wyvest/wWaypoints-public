package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.WaypointSharingSafety;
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
	private static final WaypointSharingService INSTANCE = new WaypointSharingService();
	private final SharingAuthService auth = SharingAuthService.get();
	private final SharingApiClient api = new SharingApiClient();
	private final SharingAccountStream stream = new SharingAccountStream(auth);
	private final SharingStateStore state = new SharingStateStore();
	private final SharingUploadSchedule uploads = new SharingUploadSchedule();
	private final SharedFolderUploadWork folderWork = new SharedFolderUploadWork();
	private final SharedFolderThrottledEdits folderEdits = new SharedFolderThrottledEdits();
	private final SharedFolderPermissions permissions = new SharedFolderPermissions();
	private final SharedFolderItemLimits itemLimits = new SharedFolderItemLimits();
	private final Map<String, FolderPeople> folderPeople = new HashMap<>();
	private final Map<String, WaypointSharingCodec.AppearancePolicy> folderPolicies = new HashMap<>();
	private final Set<String> folderUpdatesPending = ConcurrentHashMap.newKeySet();
	private final Set<String> notifiedIncomingInvitations = new HashSet<>();
	private volatile List<Invitation> invitations = List.of();
	private volatile String invitationContextKey = "";
	private final SharingPresenceSchedule presenceSchedule = new SharingPresenceSchedule();
	private final PushRefreshSchedule resourceRefresh = new PushRefreshSchedule();
	private long discoveryRevision;
	private long lifecycleGeneration;
	private SharingWorldContext lastContext;
	private String lastSessionToken = "";
	private boolean folderRefreshAfterUpload;
	private volatile boolean syncPending;
	private final SharingPresenceCache presence = new SharingPresenceCache((token, context) -> {
		CompletableFuture<Boolean> viaSocket = stream.presence(token, context);
		return viaSocket != null ? viaSocket : api.presence(token, context);
	}, System::currentTimeMillis);
	private final SharingPlayerDiscovery playerDiscovery = new SharingPlayerDiscovery(presence, (token, context, network) -> {
		// Who is near this player is pushed over the socket, so the common answer needs no request.
		if (!network) {
			var pushed = stream.roster(token, auth.snapshot().paid());
			if (pushed.isPresent()) return CompletableFuture.completedFuture(pushed.get());
		}
		return api.players(token, context, network);
	}, System::currentTimeMillis);
	private final SharingPlayerLookup lookup = new SharingPlayerLookup(
		auth, playerDiscovery, WaypointSharingService::context, WaypointSharingService::isLocalUsername);

	private WaypointSharingService() {
	}

	public static WaypointSharingService get() {
		return INSTANCE;
	}

	public void onWorldJoin(Minecraft client) {
		lifecycleGeneration++;
		SharingApiClient.invalidateRequests();
		folderRefreshAfterUpload = false;
		folderPolicies.clear();
		folderEdits.clear(); folderWork.dirty.clear();
		itemLimits.clear();
		permissions.clear();
		uploads.consumed();
		lastContext = null;
		syncPending = false;
		stream.reset();
		resourceRefresh.reset();
		invitations = List.of();
		invitationContextKey = "";
		notifiedIncomingInvitations.clear();
		presenceSchedule.clear();
		resourceRefresh.request(SharingLiveConnection.ALL);
		clearPlayerDiscoveryCache();
		PartySyncService.get().onWorldJoin();
		auth.ensureValidated(() -> tick(client));
	}

	public void onWorldDisconnect() {
		ClientActivityReporter.get().pause();
		SharingApiClient.invalidateRequests();
		String token = auth.sessionToken();
		SharingWorldContext disconnectContext = lastContext;
		if (!token.isBlank() && disconnectContext != null && disconnectContext.valid()) {
			api.disconnectPresence(token, disconnectContext).exceptionally(error -> null);
		}
		lifecycleGeneration++;
		folderRefreshAfterUpload = false;
		folderPolicies.clear();
		folderEdits.clear(); folderWork.dirty.clear();
		itemLimits.clear();
		permissions.clear();
		uploads.consumed();
		lastContext = null;
		stream.reset();
		resourceRefresh.reset();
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
		folderWork.dirty.unknown();
		uploads.changed(System.currentTimeMillis());
		PartySyncService.get().onLocalWaypointsChanged();
	}
	public void onLocalWaypointsSaved(JsonObject root) {
		folderWork.saved(root, state.all(), lastContext);
		uploads.changed(System.currentTimeMillis());
		PartySyncService.get().onLocalWaypointsChanged();
	}

	public void tick(Minecraft client) {
		// Nothing below talks to the backend until the launch check has said this
		// release is served, and a deprecated one never does.
		if (!SharingLaunchGate.SHARED.open()) return;
		ClientActivityReporter.get().tick(client, auth);
		if (client == null || client.player == null || client.level == null) return;
		SharingWorldContext context = context(client);
		if (context == null || !context.valid()) {
			stream.reset();
			return;
		}
		selectSharingContext(context);
		selectInvitationContext(context);
		auth.ensureValidated(() -> tick(client));
		SharingAuthService.Snapshot account = auth.snapshot();
		String token = auth.sessionToken();
		selectSharingAccount(token);
		acceptStreamRefresh(stream.tick(token));
		if (account.status() != SharingAuthService.Status.SIGNED_IN || token.isBlank()) {
			PartySyncService.get().onAuthUnavailable();
			return;
		}

		selectSharingAccount(token);
		state.selectAccount(account.minecraftUsername());
		long now = System.currentTimeMillis();
		if (api.retryAfterMillis(token) > 0) { preserveThrottledFolderEdits(); return; }
		SharingStreamPace pace = stream.pace();
		long presenceRequest = presenceSchedule.begin(context, now, pace.presenceMillis());
		if (presenceRequest != 0) {
			ensurePresence(token, context).whenComplete((online, error) -> client.execute(() -> presenceSchedule.completed(
				presenceRequest, error == null && Boolean.TRUE.equals(online), System.currentTimeMillis(), SharingRetryBackoff.retryAfterMillis(error))));
		}
		if (!presence.confirmed(token, context)) return;
		PartySyncService.get().tick(client, context, token);
		PartyWarpService.get().tick(client, context, token);
		if (!syncPending && !resourceRefresh.requested() && uploads.ready(now)) uploadLocalFolders(token, context);
		PushRefreshSchedule.Ticket read = syncPending ? null : resourceRefresh.begin(now, pace.readMillis());
		if (read != null) {
			syncPending = true;
			sync(token, context, client, read);
		}
	}

	/** Keep the account socket alive in menus; see SharingAccountStream. */
	void tickMenuStream(Minecraft client) {
		if (!SharingLaunchGate.SHARED.open()) return;
		if (client != null && client.level == null && !auth.sessionToken().isBlank()) auth.ensureValidated(null);
		acceptStreamRefresh(stream.tickMenu(client));
	}

	public long discoveryRevision() { return discoveryRevision; }

	private void acceptStreamRefresh(int refresh) {
		if ((refresh & SharingLiveConnection.OPENED) != 0) { presence.clear(); presenceSchedule.clear(); }
		if ((refresh & (SharingLiveConnection.PRESENCE | SharingLiveConnection.WORLD_PRESENCE)) != 0) { lookup.invalidate(); discoveryRevision++; }
		resourceRefresh.request(refresh & (SharingLiveConnection.INBOX | SharingLiveConnection.FOLDERS));
		if ((refresh & SharingLiveConnection.PARTY) != 0)
			PartySyncService.get().requestSync((refresh & SharingLiveConnection.INBOX) != 0);
		else if ((refresh & (SharingLiveConnection.PRESENCE | SharingLiveConnection.WORLD_PRESENCE)) != 0) PartySyncService.get().requestPresenceRefresh((refresh & SharingLiveConnection.PRESENCE) == 0);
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
		lookup.load(forceRefresh, network, (players, failure) ->
			complete(client, callback, players != null ? Result.success(players) : Result.failure(failure)),
			WaypointSharingService::message);
	}

	/** Recent verified rows can stay visible while the picker fetches a fresh list. */
	public List<Player> recentPlayers(boolean network) {
		return lookup.recent(network);
	}

	private CompletableFuture<Boolean> ensurePresence(String token, SharingWorldContext context) {
		boolean firstAcknowledgement = !presence.confirmed(token, context);
		return presence.ensure(token, context, true).thenApply(online -> {
			if (firstAcknowledgement) Minecraft.getInstance().execute(() -> {
				if (context.equals(lastContext) && token.equals(auth.sessionToken())) {
					PartySyncService.get().requestSync(false);
					lookup.warm(token, context, null);
				}
			});
			return online;
		});
	}
	private void clearPlayerDiscoveryCache() {
		presence.clear();
		lookup.clear();
		discoveryRevision++;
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
			if (error == null) resourceRefresh.request(SharingLiveConnection.ALL);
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
		int itemCount = SharedFolderItemLimits.count(WaypointSharingCodec.snapshotSelection(manager, List.of(waypoint), appearancePolicy));
		if (!SharedFolderItemLimits.canCreate(itemCount + (createdWrapper ? 1 : 0))) {
			complete(client, callback, Result.failure(SharedFolderItemLimits.ERROR));
			return;
		}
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
					itemLimits.accepted(remote.folderId(), payload);
					folderEdits.acknowledged(remote.folderId(), remote.revision(), payload);
					state.put(new SharingStateStore.FolderState(remote.folderId(), sharedFolder.getId(), remote.serverKey(), remote.worldKey(),
						remote.dimensionKey(), remote.revision(), WaypointSharingCodec.hash(payload), true));
					resourceRefresh.request(SharingLiveConnection.ALL);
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
			if (error == null) resourceRefresh.request(SharingLiveConnection.ALL);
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
					resourceRefresh.request(SharingLiveConnection.ALL);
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
					resourceRefresh.request(SharingLiveConnection.ALL);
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
		resourceRefresh.request(SharingLiveConnection.ALL);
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
		if (invitation == null || token.isBlank()
			|| !com.wwaypoints.client.hoplite.HoplitePartyIntegration.allowsInvitationResponse(invitation, accept)) {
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
		resourceRefresh.request(SharingLiveConnection.ALL);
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
					resourceRefresh.request(SharingLiveConnection.ALL);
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

	private void sync(String token, SharingWorldContext context, Minecraft client, PushRefreshSchedule.Ticket read) {
		int scope = read.scope();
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
			if (generation == lifecycleGeneration) {
				syncPending = false;
				resourceRefresh.complete(read, error != null, System.currentTimeMillis(), SharingRetryBackoff.retryAfterMillis(error));
			}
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
			if (!context.equals(lastContext)) { lookup.invalidate(); discoveryRevision++; }
			lastContext = context;
			return;
		}
		boolean partyNetworkChanged = lastContext != null && !context.sameServerNetwork(lastContext);
		if (!context.sameLocation(lastContext)) {
			lifecycleGeneration++;
			SharingApiClient.invalidateRequests();
			folderRefreshAfterUpload = false;
			folderPolicies.clear();
			folderEdits.clear(); folderWork.dirty.clear();
			itemLimits.clear();
			permissions.clear();
			folderPeople.clear();
			uploads.consumed();
			syncPending = false;
			folderUpdatesPending.clear();
			resourceRefresh.reset();
			resourceRefresh.request(SharingLiveConnection.ALL);
			if (partyNetworkChanged) PartySyncService.get().onWorldJoin();
		}
		lastContext = context;
		clearPlayerDiscoveryCache();
		presenceSchedule.clear();
	}

	private void selectSharingAccount(String token) {
		if (token.equals(lastSessionToken)) return;
		lastSessionToken = token;
		lifecycleGeneration++;
		SharingApiClient.invalidateRequests();
		syncPending = false;
		folderUpdatesPending.clear();
		folderRefreshAfterUpload = false;
		folderPolicies.clear();
		folderEdits.clear(); folderWork.dirty.clear();
		itemLimits.clear();
		uploads.consumed();
		permissions.clear();
		folderPeople.clear();
		resourceRefresh.reset();
		resourceRefresh.request(SharingLiveConnection.ALL);
		presenceSchedule.clear();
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
		if (api.retryAfterMillis(token) > 0L) preserveThrottledFolderEdits();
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
			if (local == null || remote.revision() >= local.revision()) itemLimits.observe(remote.folderId(), remote.folder());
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
				folderEdits.remove(remote.folderId());
				SharedFolderPermissions.reconcile(WaypointsClient.waypointManager, state, remote, local, context.dimensionKey());
				SharingStateStore.FolderState reconciled = state.get(remote.folderId());
				if (reconciled != null) localFolderHash(reconciled.localFolderId(), remote);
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
			if (remote.revision() == local.revision()) {
				folderEdits.observed(remote.folderId(), local.revision(), localChanged ? remote.folder() : snapshot);
				if (!localChanged) folderEdits.settled(remote.folderId());
			}
			if (localChanged && remote.revision() == local.revision()) {
				snapshot = WaypointSharingCodec.snapshotFolderUpdate(WaypointsClient.waypointManager, local.localFolderId(), remote.owned(), snapshot);
				hash = WaypointSharingCodec.hash(snapshot);
				publishFolderUpdate(token, local, snapshot);
				continue;
			}
			if (remote.revision() > local.revision()) {
				if (localChanged && folderEdits.unresolved(remote.folderId(), local.revision(), SharingToastService::folderSyncPaused)) continue;
				JsonObject rebased = localChanged ? folderEdits.rebase(remote.folderId(), local.revision(), snapshot, remote.folder()) : null;
				if (rebased != null && !WaypointSharingSafety.acceptsIncoming(rebased)) continue;
				String localFolderId = WaypointSharingCodec.replaceSharedFolder(
					WaypointsClient.waypointManager,
					local.localFolderId(),
					remote.folder()
				);
				if (localFolderId != null) {
					state.put(local.withSnapshot(localFolderId, remote.revision(), localFolderHash(localFolderId, remote), remote.owned()));
					if (rebased != null && !rebased.equals(remote.folder())) {
						WaypointSharingCodec.replaceSharedFolder(WaypointsClient.waypointManager, localFolderId, rebased);
						uploads.changed(System.currentTimeMillis());
					} else folderEdits.settled(remote.folderId());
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
		folderEdits.retain(remoteIds);
		itemLimits.retain(remoteIds);
		folderPolicies.keySet().retainAll(remoteIds);
		folderPeople.keySet().retainAll(remoteIds);
		invitations = SharedFolderInvitationReconciler.withoutAcceptedMembers(invitations, folderPeople);
	}

	private void uploadLocalFolders(String token, SharingWorldContext context) {
		if (api.retryAfterMillis(token) > 0L) { preserveThrottledFolderEdits(); return; }
		if (!SharedFolderUploadWork.canDispatch(folderUpdatesPending.size())) return;
		uploads.consumed();
		for (SharingStateStore.FolderState local : state.all()) {
			if (!folderWork.dirty.pending(local.localFolderId())) continue;
			if (folderUpdatesPending.contains(local.remoteId())) { uploads.queued(System.currentTimeMillis()); continue; }
			if (!SharedFolderUploadWork.canDispatch(folderUpdatesPending.size())) { uploads.queued(System.currentTimeMillis()); break; }
			if (!permissions.canEdit(local.remoteId(), local.owned())) continue;
			if (!context.serverKey().equals(local.serverKey()) || !context.worldKey().equals(local.worldKey())
				|| !context.dimensionKey().equals(local.dimensionKey()) || local.revision() <= 0
				|| WaypointsClient.waypointManager.getById(local.localFolderId()) == null) continue;
			WaypointSharingCodec.AppearancePolicy policy = folderPolicies.get(local.remoteId());
			if (policy == null) {
				resourceRefresh.request(SharingLiveConnection.FOLDERS);
				continue;
			}
			JsonObject snapshot = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, local.localFolderId(), policy);
			if (WaypointSharingCodec.hash(snapshot).equals(local.payloadHash())) {
				folderWork.dirty.consumed(local.localFolderId()); folderEdits.settled(local.remoteId()); continue;
			}
			snapshot = WaypointSharingCodec.snapshotFolderUpdate(WaypointsClient.waypointManager, local.localFolderId(), local.owned(), snapshot);
			publishFolderUpdate(token, local, snapshot);
		}
	}

	private String localFolderHash(String id, SharingApiClient.SharedFolder remote) {
		permissions.lock(WaypointsClient.waypointManager, id, remote.canEdit());
		// Compare edits against the imported local representation, never raw wire JSON.
		JsonObject snapshot = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, id,
			WaypointSharingCodec.appearancePolicy(remote.folder()));
		folderEdits.acknowledged(remote.folderId(), remote.revision(), snapshot);
		return WaypointSharingCodec.hash(snapshot);
	}

	private void preserveThrottledFolderEdits() {
		SharedFolderUploadWork.preserve(lastContext, state.all(), permissions, folderEdits);
	}

	private void publishFolderUpdate(
		String token,
		SharingStateStore.FolderState local,
		JsonObject snapshot
	) {
		if (!permissions.canEdit(local.remoteId(), local.owned())) return;
		if (!SharedFolderUploadWork.canDispatch(folderUpdatesPending.size())) {
			folderWork.dirty.changed(local.localFolderId()); uploads.queued(System.currentTimeMillis()); return;
		}
		if (api.retryAfterMillis(token) > 0L) {
			folderEdits.throttled(local.remoteId());
			uploads.changed(System.currentTimeMillis());
			return;
		}
		if (!itemLimits.canPublish(local.remoteId(), snapshot)) {
			if (itemLimits.firstRejection(local.remoteId())) SharingToastService.folderLimitReached();
			return;
		}
		if (!folderUpdatesPending.add(local.remoteId())) return;
		folderWork.dirty.consumed(local.localFolderId());
		SharingEditAttribution.annotateLocalChanges(snapshot, SharingEditAttribution.localUsername());
		String hash = WaypointSharingCodec.hash(snapshot);
		long generation = lifecycleGeneration;
		String name = SharedFolderUploadWork.name(local.localFolderId());
		// Compare-and-swap against the revision this local tree was actually based on.
		api.updateFolder(token, local.remoteId(), local.revision(), name, snapshot).whenComplete((revision, error) -> Minecraft.getInstance().execute(() -> {
			if (generation != lifecycleGeneration || !token.equals(auth.sessionToken())) return;
			folderUpdatesPending.remove(local.remoteId());
			if (error == null) {
				itemLimits.accepted(local.remoteId(), snapshot);
				state.put(local.withSnapshot(local.localFolderId(), revision, hash, local.owned()));
				folderEdits.acknowledged(local.remoteId(), revision, snapshot);
			}
			if (folderEdits.failed(local.remoteId(), error)) {
				folderWork.dirty.changed(local.localFolderId());
				uploads.failed(error, System.currentTimeMillis());
				return;
			}
			if (error != null || (folderRefreshAfterUpload && folderUpdatesPending.isEmpty())) {
				folderRefreshAfterUpload = false;
				resourceRefresh.request(SharingLiveConnection.FOLDERS);
			}
		}));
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

	static String message(Throwable error) { return SharingFailureMessages.message(error); }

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
