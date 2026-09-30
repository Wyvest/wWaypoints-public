package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import net.minecraft.client.Minecraft;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

public final class PartySyncService {
	private static final long SYNC_INTERVAL_MS = 30_000L;
	static final int PARTY_COLOR = 0xB15AE9;
	static final String DEFAULT_FOLDER_NAME = "Party Folder";
	private static final PartySyncService INSTANCE = new PartySyncService();

	private final SharingAuthService auth = SharingAuthService.get();
	private final SharingApiClient api = new SharingApiClient();
	private final PartyNotificationService notifications = new PartyNotificationService();
	private final SharingUploadSchedule uploads = new SharingUploadSchedule();
	private final PartyTimingDiagnostics timing = new PartyTimingDiagnostics();
	private final PartySyncDiagnostics diagnostics = new PartySyncDiagnostics();
	private final PartyRefreshCoordinator refreshes = new PartyRefreshCoordinator();
	private final PartyRecoverySchedule recovery = new PartyRecoverySchedule();
	private final PartyLocalPresence localPresence = new PartyLocalPresence();
	private final NativePartyCleanup nativeCleanup = new NativePartyCleanup();
	private final PartyDimensionSnapshots dimensionSnapshots = new PartyDimensionSnapshots();
	private final PartyEditRebase edits = new PartyEditRebase();
	private SharingApiClient.WaypointParty latestParty;
	private String knownPartyServerKey = "";
	private long lifecycleGeneration;
	private final Set<String> transientIds = new HashSet<>();
	private volatile Info info = Info.none();
	private long nextSyncAt;
	private boolean syncPending;
	private boolean updatePending;
	private boolean refreshBeforeUpload;
	private long refreshRequestedAt;
	private String localFolderId;
	private long localContextEpoch;
	private long localRevision;
	private String localPayloadHash = "";
	private JsonObject dimensionSwitchSnapshot;

	private PartySyncService() {
	}

	public static PartySyncService get() {
		return INSTANCE;
	}

	public Info snapshot() {
		return localPresence.apply(info, System.currentTimeMillis());
	}

	/** Presentation only: native party commands must retain their original roster target. */
	public String displayUsername(String username) {
		return localPresence.displayUsername(com.wwaypoints.client.util.LocalPlayerIdentity.canonicalSelf(username));
	}

	/** Wait for scoped identity discovery before interpreting a nickname as a departure. */
	public boolean nativeRosterResolved() { return localPresence.rosterResolved(info); }

	SharingApiClient.WaypointParty latestParty() { return latestParty; }

	public boolean onCurrentNetwork() {
		SharingWorldContext current = SharingContextResolver.resolve(Minecraft.getInstance());
		return info.present() && current != null && (info.localOnly()
			&& com.wwaypoints.client.hoplite.HoplitePartyIntegration.active()
			|| !knownPartyServerKey.isBlank() && com.wwaypoints.client.hoplite.HopliteNetwork.sameNetwork(knownPartyServerKey, current.serverKey()));
	}

	/** Materializes the free/local representation without creating backend state. */
	public void ensureLocalShell(String owner, List<String> roster, boolean owned) {
		WaypointManager manager = WaypointsClient.waypointManager;
		if (manager == null || owner == null || owner.isBlank() || roster == null || roster.isEmpty()) return;
		nativeCleanup.resume(nativeAccount());
		Waypoint folder = localFolderId != null ? manager.getById(localFolderId) : null;
		if (folder == null || folder.getType() != Waypoint.Type.FOLDER) {
			folder = manager.createEmptyFolder(DEFAULT_FOLDER_NAME, PARTY_COLOR);
			if (folder == null) return;
			localFolderId = folder.getId();
			localPayloadHash = WaypointSharingCodec.hash(WaypointSharingCodec.snapshotFolder(manager, localFolderId));
			refreshTransientIds();
		}
		if (info.present() && !info.localOnly()) info = info.withLocalFolderId(localFolderId);
		else {
			Info shell = Info.localShell(owner, owned, roster, localFolderId);
			if (!info.localOnly() || !info.owner().equalsIgnoreCase(shell.owner())
				|| !new HashSet<>(info.members()).equals(new HashSet<>(shell.members()))) requestSync(false);
			info = shell;
		}
	}

	public void clearLocalShell() {
		if (!info.localOnly()) return;
		clearLocalFolder();
		info = Info.none();
	}

	/** Native chat confirmation takes effect immediately, independently of cloud availability. */
	public void confirmNativePartyEnded(boolean disband, Consumer<WaypointSharingService.Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = SharingContextResolver.resolve(client);
		Info departed = info.localOnly() || context != null && com.wwaypoints.client.hoplite.HopliteNetwork.sameNetwork(knownPartyServerKey, context.serverKey()) ? info : Info.none();
		nativeCleanup.confirmed(nativeAccount(), context, departed, disband);
		clearLocalFolder();
		onWorldJoin();
		info = Info.none();
		knownPartyServerKey = "";
		complete(client, callback, WaypointSharingService.Result.success(disband ? "Party disbanded." : "You left the party."));
	}

	public boolean nativePartyCleanupPending() {
		return nativeCleanup.pending(nativeAccount());
	}

	NativePartyCleanup.CreateAttempt beginInvitationAcceptance(SharingWorldContext context, String partyId) {
		if (context == null || nativeCleanup.blocked(nativeAccount())) return null;
		return nativeCleanup.beginAcceptance(nativeAccount(), context.serverKey(), partyId);
	}

	boolean finishInvitationAcceptance(NativePartyCleanup.CreateAttempt attempt) {
		return nativeCleanup.finishAcceptance(attempt);
	}

	private static String nativeAccount() {
		// Hoplite can confirm a departure before backend authentication completes.
		return Minecraft.getInstance().getUser().getName();
	}

	public PartySyncDiagnostics.Snapshot diagnostics() { return diagnostics.snapshot(); }
	public List<PartySyncDiagnostics.Event> diagnosticEvents() { return diagnostics.drainEvents(); }

	private void trace(String kind, long revision, long requestId, long durationMs, long callbackQueueMs) {
		diagnostics.event(kind, revision, requestId, syncPending, updatePending, durationMs, callbackQueueMs);
	}

	private void observeQueue(long now) {
		diagnostics.observe(now, uploads.pending(), syncPending && refreshBeforeUpload, updatePending,
			refreshBeforeUpload && now >= nextSyncAt);
	}

	public synchronized Set<String> transientWaypointIds() {
		return Set.copyOf(transientIds);
	}

	public synchronized boolean isReceivedWaypoint(String waypointId) {
		return !info.owned() && transientIds.contains(waypointId);
	}

	void onWorldJoin() {
		localPresence.reset();
		edits.clear();
		recovery.request();
		diagnostics.reset();
		refreshes.invalidate();
		refreshBeforeUpload = false;
		refreshRequestedAt = 0L;
		lifecycleGeneration++;
		latestParty = null;
		uploads.consumed();
		localFolderId = null;
		localContextEpoch = 0L;
		localRevision = 0L;
		localPayloadHash = "";
		dimensionSwitchSnapshot = null;
		dimensionSnapshots.clear();
		synchronized (this) {
			transientIds.clear();
		}
		nextSyncAt = 0L;
		syncPending = false;
		updatePending = false;
	}

	void onWorldDisconnect() {
		onWorldJoin();
	}

	void onAuthUnavailable() {
		localPresence.reset();
		recovery.request();
		notifications.reset();
		refreshes.invalidate();
		refreshBeforeUpload = false;
		refreshRequestedAt = 0L;
		lifecycleGeneration++;
		syncPending = false;
		updatePending = false;
		nextSyncAt = 0L;
		if (!info.localOnly()) {
			clearLocalFolder();
			info = Info.none();
		}
		knownPartyServerKey = "";
	}

	void onLocalWaypointsChanged() {
		refreshTransientIds();
		if (!info.active() || !info.canEdit() || localFolderId == null || localSnapshotHash().equals(localPayloadHash)) return;
		uploads.changed(System.currentTimeMillis());
		observeQueue(System.currentTimeMillis());
	}

	public void beginDimensionChange() {
		Waypoint folder = localFolderId == null ? null : WaypointsClient.waypointManager.getById(localFolderId);
		dimensionSwitchSnapshot = info.present() && folder != null
			? WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId) : null;
		if (dimensionSwitchSnapshot != null) {
			dimensionSnapshots.remember(WaypointsClient.getActiveDimensionId(), dimensionSwitchSnapshot,
				localContextEpoch, localRevision, localPayloadHash, edits.checkpoint());
		}
		// A menu-only dimension change has no world-disconnect event. Old requests
		// must not acknowledge or import a different dimension into this manager.
		lifecycleGeneration++;
		refreshes.invalidate();
		syncPending = false;
		updatePending = false;
		uploads.consumed();
		refreshBeforeUpload = true;
		refreshRequestedAt = 0L;
		requestSync(false);
	}

	public void finishDimensionChange() {
		edits.clear();
		if (!info.present()) { dimensionSwitchSnapshot = null; return; }
		JsonObject template = dimensionSwitchSnapshot != null ? dimensionSwitchSnapshot
			: latestParty != null ? latestParty.folder() : null;
		PartyDimensionSnapshots.View view = dimensionSnapshots.restoreView(WaypointsClient.getActiveDimensionId(), template);
		JsonObject snapshot = view.payload();
		dimensionSwitchSnapshot = null;
		if (snapshot == null) { localFolderId = null; refreshTransientIds(); nextSyncAt = 0L; return; }
		String imported = WaypointSharingCodec.replaceSharedFolder(WaypointsClient.waypointManager, null, snapshot);
		if (imported == null) { nextSyncAt = 0L; return; }
		localFolderId = imported;
		localRevision = view.revision();
		localContextEpoch = view.contextEpoch();
		edits.restore(view.edits());
		normalizeLocalPartyFolderName();
		setGuestLock(info.canEdit());
		localPayloadHash = view.hash().isBlank() ? localSnapshotHash() : view.hash();
		if (view.edits() == null && latestParty != null) {
			edits.acknowledged(info.partyId(), latestParty.contextEpoch(),
				WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId));
		}
		refreshTransientIds();
		info = info.withLocalFolderId(imported);
	}

	void requestSync(boolean includeNotifications) {
		localPresence.request();
		recovery.request();
		trace("refresh_requested", localRevision, 0L, 0L, 0L);
		nextSyncAt = 0L;
		if (includeNotifications) notifications.requestSync();
	}

	public void requestImmediateSync() {
		requestSync(false);
	}

	void tick(Minecraft client, SharingWorldContext context, String token, boolean live) {
		if (client == null || context == null || token == null || token.isBlank()) return;
		if (api.retryAfterMillis(token) > 0) return;
		nativeCleanup.tick(client, api, nativeAccount(), token);
		if (nativeCleanup.blocked(nativeAccount())) return;
		if (!com.wwaypoints.client.hoplite.HoplitePartyIntegration.active() && !info.present()) return;
		localPresence.tick(client, api, context, token, info, System.currentTimeMillis(), live);
		// A local shell may belong to an existing sponsored backend party. World,
		// roster and live hints allow one recovery read even for a free member.
		if (!recovery.canRead(info.localOnly(), auth.snapshot().paid(),
			com.wwaypoints.client.hoplite.HoplitePartyIntegration.awaitingAcceptedParty())) return;
		notifications.tick(client, token, live);
		long expectedLifecycle = lifecycleGeneration;
		long now = System.currentTimeMillis();
		diagnostics.tick(now);
		observeQueue(now);
		publishQueued(client, token, context, now);
		if (syncPending || now < nextSyncAt) return;
		if (refreshRequestedAt == 0L) refreshRequestedAt = now;
		if (updatePending && !uploads.refreshOverdue(now, refreshRequestedAt)) return;
		if (!updatePending && localPartyEditable() && deferRefresh(now)) return;
		syncPending = true;
		long recoveryRequest = recovery.started();
		long readRequest = refreshes.begin();
		long readStarted = System.nanoTime();
		trace("read_started", localRevision, readRequest, 0L, 0L);
		refreshRequestedAt = 0L;
		observeQueue(now);
		nextSyncAt = now + (live && !com.wwaypoints.client.hoplite.HoplitePartyIntegration.hasConfirmedDisconnects()
			? SharingLiveConnection.SAFETY_REFRESH_MS : SYNC_INTERVAL_MS);
		api.party(token, context).whenComplete((party, error) -> {
			long readCompleted = System.nanoTime();
			client.execute(() -> {
				if (expectedLifecycle != lifecycleGeneration) return;
				trace(error == null ? "read_completed" : "read_failed", party != null ? party.revision() : 0L, readRequest,
					java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(readCompleted - readStarted),
					java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - readCompleted));
				if (!refreshes.accepts(readRequest)) {
					trace("read_discarded", party != null ? party.revision() : 0L, readRequest, 0L, 0L);
					return;
				}
				syncPending = false;
				if (SharingRetryBackoff.isThrottled(error)) {
					recovery.throttled(recoveryRequest);
					nextSyncAt = System.currentTimeMillis() + SharingRetryBackoff.retryAfterMillis(error);
					return;
				}
				boolean retryRecovery = recovery.completed(recoveryRequest, error != null);
				if (error != null && info.localOnly() && retryRecovery) {
					nextSyncAt = Math.min(nextSyncAt, System.currentTimeMillis() + 2_000L);
				}
				observeQueue(System.currentTimeMillis());
				if (error == null && expectedLifecycle == lifecycleGeneration) {
					if (updatePending) trace("read_deferred", party != null ? party.revision() : 0L, readRequest, 0L, 0L);
					refreshes.complete(readRequest, updatePending, () -> {
					if (expectedLifecycle != lifecycleGeneration) return;
						refreshBeforeUpload = false;
						reconcile(client, token, context, party, readRequest);
						publishQueued(client, token, context, System.currentTimeMillis());
					});
				} else if (error != null && refreshBeforeUpload) {
					// Recovery gates writes; do not strand edits behind the live safety interval.
					nextSyncAt = System.currentTimeMillis() + SYNC_INTERVAL_MS;
				}
			});
		});
	}

	private boolean deferRefresh(long now) {
		if (refreshRequestedAt == 0L) refreshRequestedAt = now;
		return uploads.deferRefresh(now, refreshRequestedAt, refreshBeforeUpload);
	}

	private boolean localPartyEditable() {
		Waypoint folder = localFolderId != null ? WaypointsClient.waypointManager.getById(localFolderId) : null;
		return latestParty != null && info.canEdit() && info.active() && folder != null
			&& folder.getType() == Waypoint.Type.FOLDER && latestParty.contextEpoch() == localContextEpoch && localRevision > 0L;
	}

	private void publishQueued(Minecraft client, String token, SharingWorldContext context, long now) {
		// Scope-only hints include our own writes. Prioritize queued edits, retaining the
		// server's base-revision check and a recovery read after conflicts or uncertain writes.
		if (api.retryAfterMillis(token) > 0 || !uploads.canUpload(now, updatePending, refreshBeforeUpload)) return;
		if (!localPartyEditable()) {
			if (localFolderId != null) nextSyncAt = 0L;
			uploads.consumed();
			return;
		}
		JsonObject payload = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId);
		String hash = WaypointSharingCodec.hash(payload);
		if (!hash.equals(localPayloadHash)) publish(client, token, context, latestParty, payload);
		else uploads.consumed();
	}

	public void create(
		Waypoint seed,
		List<String> members,
		Consumer<WaypointSharingService.Result<String>> callback
	) {
		create(seed, members, SharingAuthService.get().snapshot().minecraftUsername(), callback);
	}

	public void create(
		Waypoint seed,
		List<String> members,
		String hostUsername,
		Consumer<WaypointSharingService.Result<String>> callback
	) {
		create(seed, members, hostUsername, false, callback);
	}

	void createForPromotion(String host, Consumer<WaypointSharingService.Result<String>> callback) {
		create(null, WaypointSharingService.isLocalUsername(host) ? List.of() : List.of(host), host, true, callback);
	}

	private void create(Waypoint seed, List<String> members, String hostUsername, boolean promotion,
		Consumer<WaypointSharingService.Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = SharingContextResolver.resolve(client);
		String token = auth.sessionToken();
		if (nativeCleanup.blocked(nativeAccount())) {
			complete(client, callback, WaypointSharingService.Result.failure("Waiting for the previous Party Folder to close."));
			return;
		}
		long expectedLifecycle = lifecycleGeneration;
		if (members != null && members.stream().anyMatch(WaypointSharingService::isLocalUsername)) {
			complete(client, callback, WaypointSharingService.Result.failure("You cannot share with yourself."));
			return;
		}
		if (info.present() && !info.localOnly()) {
			complete(client, callback, WaypointSharingService.Result.failure("You already have an active Party Folder."));
			return;
		}
		if (token.isBlank()) {
			complete(client, callback, WaypointSharingService.Result.failure("Minecraft account verification is required before sharing."));
			return;
		}
		if (context == null || !context.valid()) {
			complete(client, callback, WaypointSharingService.Result.failure(SharingContextResolver.unavailableMessage(client)));
			return;
		}
		WaypointManager manager = WaypointsClient.waypointManager;
		Waypoint existingShell = seed == null && localFolderId != null ? manager.getById(localFolderId) : null;
		Waypoint folder = seed != null && seed.getType() == Waypoint.Type.FOLDER
			? seed : existingShell != null ? existingShell : manager.createEmptyFolder(DEFAULT_FOLDER_NAME, PARTY_COLOR);
		boolean createdFolder = folder != seed && folder != existingShell;
		if (folder == null || (createdFolder && seed != null && !canMoveIntoParty(seed))) {
			if (folder != null) manager.removeWaypoint(folder);
			complete(client, callback, WaypointSharingService.Result.failure("That waypoint cannot be placed in a Party Folder."));
			return;
		}
		if (createdFolder && seed != null && manager.getById(seed.getId()) == null) {
			manager.removeWaypoint(folder);
			complete(client, callback, WaypointSharingService.Result.failure("Could not create the Party Folder."));
			return;
		}
		JsonObject payload = WaypointSharingCodec.snapshotFolder(manager, folder.getId());
		SharingEditAttribution.annotateLocalChanges(payload, SharingEditAttribution.localUsername());
		NativePartyCleanup.CreateAttempt attempt = nativeCleanup.beginCreate(nativeAccount(), context.serverKey());
		var creation = promotion ? SharingOfferService.get().power(token, context, hostUsername,
			members != null ? members : List.of(), payload, null)
			: api.createParty(token, context, hostUsername, members != null ? members : List.of(), payload);
		creation.whenComplete((party, error) ->
			client.execute(() -> {
				nativeCleanup.finishCreate(attempt, party);
				if (expectedLifecycle != lifecycleGeneration) {
					complete(client, callback, WaypointSharingService.Result.failure("The party changed while the request was pending."));
					return;
				}
				if (error == null) {
					SharingWorldContext currentContext = SharingContextResolver.resolve(client);
					if (manager != WaypointsClient.waypointManager || manager.getById(folder.getId()) != folder
						|| currentContext == null || !context.instanceKey().equals(currentContext.instanceKey())) {
						nextSyncAt = 0L;
						complete(client, callback, WaypointSharingService.Result.failure("The world changed while the Party Folder started. Reopen sharing to check its status."));
						return;
					}
					if (createdFolder && seed != null) {
						manager.removeWaypointFromGroup(seed.getId());
						manager.removeWaypointFromFolder(seed.getId());
						manager.addMemberToFolder(folder, seed);
					}
					adoptLocalParty(party, folder.getId(), payload);
					if (createdFolder && seed != null) {
						JsonObject localPayload = WaypointSharingCodec.snapshotFolder(manager, folder.getId());
						publish(client, token, context, party, localPayload);
					}
					WaypointsClient.saveWaypoints();
					complete(client, callback, WaypointSharingService.Result.success("Party Folder started."));
					return;
				}
				if (isApiError(error, "already_in_party")) {
					recoverExistingParty(client, token, context, manager, folder, createdFolder, callback, error);
					return;
				}
				if (createdFolder) manager.removeWaypoint(folder);
				WaypointsClient.saveWaypoints();
				complete(client, callback, WaypointSharingService.Result.failure(message(error)));
			}));
	}

	private void recoverExistingParty(Minecraft client, String token, SharingWorldContext context,
		WaypointManager manager, Waypoint attemptedFolder, boolean createdFolder,
		Consumer<WaypointSharingService.Result<String>> callback, Throwable createError) {
		long expectedLifecycle = lifecycleGeneration;
		api.party(token, context).whenComplete((existing, recoveryError) -> client.execute(() -> {
			if (expectedLifecycle != lifecycleGeneration) {
				complete(client, callback, WaypointSharingService.Result.failure("The party changed while the request was pending."));
				return;
			}
			if (recoveryError == null && existing != null) {
				if (createdFolder && manager.getById(attemptedFolder.getId()) == attemptedFolder) {
					manager.removeWaypoint(attemptedFolder);
				}
				reconcile(client, token, context, existing, 0L);
				WaypointsClient.saveWaypoints();
				complete(client, callback, WaypointSharingService.Result.success("Existing Party Folder restored."));
				return;
			}
			if (createdFolder && manager.getById(attemptedFolder.getId()) == attemptedFolder) {
				manager.removeWaypoint(attemptedFolder);
			}
			WaypointsClient.saveWaypoints();
			complete(client, callback, WaypointSharingService.Result.failure(
				recoveryError == null ? message(createError) : message(recoveryError)));
		}));
	}

	private static boolean canMoveIntoParty(Waypoint waypoint) {
		return waypoint != null && waypoint.getType() != Waypoint.Type.FOLDER
			&& !waypoint.isDeathWaypoint() && !waypoint.isAutoSupplyDrop()
			&& !waypoint.isAutoPickWaypoint() && !WaypointsClient.isAutoPickWaypoint(waypoint);
	}

	public void invite(String username, Consumer<WaypointSharingService.Result<String>> callback) {
		invite(username, true, callback);
	}

	public void inviteFolderOnly(String username, Consumer<WaypointSharingService.Result<String>> callback) {
		invite(username, false, callback);
	}

	private void invite(String username, boolean inviteToHoplite,
		Consumer<WaypointSharingService.Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = SharingContextResolver.resolve(client);
		Info current = info;
		if (WaypointSharingService.isLocalUsername(username)) {
			complete(client, callback, WaypointSharingService.Result.failure("You cannot share with yourself."));
			return;
		}
		if (!current.present() || context == null) {
			complete(client, callback, WaypointSharingService.Result.failure("Only the party host can invite players."));
			return;
		}
		if (inviteToHoplite && com.wwaypoints.client.hoplite.HoplitePartyIntegration
			.inviteLinkedMember(current.partyId(), username, callback)) return;
		if (inviteToHoplite ? !current.owned() : !current.canCoordinate()) {
			complete(client, callback, WaypointSharingService.Result.failure(
				"Only the party host or a permitted Hoplite party member can invite players."));
			return;
		}
		long expectedLifecycle = lifecycleGeneration;
		api.inviteParty(auth.sessionToken(), context, current.partyId(), username).whenComplete((ignored, error) -> client.execute(() -> {
			if (expectedLifecycle != lifecycleGeneration) return;
			if (error == null) {
				nextSyncAt = 0L;
				if (inviteToHoplite)
					com.wwaypoints.client.hoplite.HoplitePartyIntegration.inviteLinkedPlayer(current.partyId(), username);
			}
			complete(client, callback, error == null
				? WaypointSharingService.Result.success(username + " was invited to the party.")
				: WaypointSharingService.Result.failure(message(error), errorCodeOf(error)));
		}));
	}

	public void removeMember(String username, Consumer<WaypointSharingService.Result<String>> callback) {
		if (com.wwaypoints.client.hoplite.HoplitePartyIntegration.removeLinkedMember(username, callback)) return;
		removeMemberFromFolder(username, callback);
	}

	public void removeMemberFromFolder(String username, Consumer<WaypointSharingService.Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		Info current = info;
		if (!current.present() || !current.canCoordinate()) {
			complete(client, callback, WaypointSharingService.Result.failure("Only the party host can remove players."));
			return;
		}
		long expectedLifecycle = lifecycleGeneration;
		api.removePartyMember(auth.sessionToken(), current.partyId(), username).whenComplete((ignored, error) -> client.execute(() -> {
			if (expectedLifecycle != lifecycleGeneration) return;
			if (error == null) nextSyncAt = 0L;
			complete(client, callback, error == null
				? WaypointSharingService.Result.success(username + " was removed from the party.")
				: WaypointSharingService.Result.failure(message(error)));
		}));
	}

	public void leave(Consumer<WaypointSharingService.Result<String>> callback) {
		if (com.wwaypoints.client.hoplite.HoplitePartyIntegration.leaveLinkedParty(callback)) return;
		leaveFolderOnly(callback);
	}

	public void transferOwnership(String username, Consumer<WaypointSharingService.Result<String>> callback) {
		if (com.wwaypoints.client.hoplite.HoplitePartyIntegration.transferLinkedOwnership(username, callback)) return;
		complete(Minecraft.getInstance(), callback, WaypointSharingService.Result.failure(
			"Party ownership can only be transferred through Hoplite Party Management."));
	}

	/** Transfers only the backend folder after Hoplite confirms the new party leader. */
	public void transferFolderOwnership(String username, Consumer<WaypointSharingService.Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		Info current = info;
		if (!current.present() || !current.canCoordinate() || username == null
			|| !localPresence.containsMember(com.wwaypoints.client.hoplite.HoplitePartyIntegration.partyMembers(), username)) {
			complete(client, callback, WaypointSharingService.Result.failure("That player is no longer in the party."));
			return;
		}
		long expectedLifecycle = lifecycleGeneration;
		api.transferParty(auth.sessionToken(), current.partyId(), username).whenComplete((ignored, error) -> client.execute(() -> {
			if (expectedLifecycle != lifecycleGeneration) return;
			if (error == null) nextSyncAt = 0L;
			complete(client, callback, error == null
				? WaypointSharingService.Result.success(username + " now leads the Party Folder.")
				: WaypointSharingService.Result.failure(message(error)));
		}));
	}

	/** Leaves the wWaypoints Party Folder after the server party departure is already confirmed. */
	public void leaveFolderOnly(Consumer<WaypointSharingService.Result<String>> callback) {
		partyAction(false, callback);
	}

	public void disband(Consumer<WaypointSharingService.Result<String>> callback) {
		if (com.wwaypoints.client.hoplite.HoplitePartyIntegration.disbandLinkedParty(callback)) return;
		disbandFolderOnly(callback);
	}

	public void disbandFolderOnly(Consumer<WaypointSharingService.Result<String>> callback) {
		partyAction(true, callback);
	}

	private void partyAction(boolean disband, Consumer<WaypointSharingService.Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		Info current = info;
		if (current.localOnly()) {
			clearLocalFolder();
			onWorldJoin();
			info = Info.none();
			knownPartyServerKey = "";
			complete(client, callback, WaypointSharingService.Result.success(
				disband ? "Party disbanded." : "You left the party."));
			return;
		}
		if (!current.present() || (disband ? !current.canCoordinate() : current.owned())) {
			complete(client, callback, WaypointSharingService.Result.failure(disband
				? "Only the party host can disband the party." : "The party host must disband the party."));
			return;
		}
		long expectedLifecycle = lifecycleGeneration;
		var request = disband
			? api.disbandParty(auth.sessionToken(), current.partyId())
			: api.leaveParty(auth.sessionToken(), current.partyId());
		request.whenComplete((ignored, error) -> client.execute(() -> {
			if (expectedLifecycle != lifecycleGeneration) return;
			if (error == null) {
				clearLocalFolder();
				// Invalidate old callbacks and release their pending flags together.
				// Otherwise leaving during a GET can stall the next party forever.
				onWorldJoin();
				info = Info.none();
				knownPartyServerKey = "";
			}
			complete(client, callback, error == null
				? WaypointSharingService.Result.success(disband ? "Party disbanded." : "You left the party.")
				: WaypointSharingService.Result.failure(message(error)));
		}));
	}

	private void reconcile(Minecraft client, String token, SharingWorldContext context, SharingApiClient.WaypointParty party, long readRequest) {
		trace("reconcile", party != null ? party.revision() : 0L, readRequest, 0L, 0L);
		if (party != null && party.folder() != null && !context.dimensionKey().equals(party.dimensionKey())) {
			refreshBeforeUpload = true;
			nextSyncAt = System.currentTimeMillis() + 2_000L;
			trace("dimension_response_ignored", party.revision(), readRequest, 0L, 0L);
			return;
		}
		latestParty = party;
		if (party == null) {
			if (info.localOnly()) return;
			com.wwaypoints.client.hoplite.HoplitePartyIntegration.folderUnavailable(info.partyId(), info.owner());
			clearLocalFolder();
			info = Info.none();
			knownPartyServerKey = "";
			return;
		}
		knownPartyServerKey = party.serverKey();
		if (com.wwaypoints.client.hoplite.HopliteNetwork.sameNetwork(context.serverKey(), party.serverKey())) {
			com.wwaypoints.client.hoplite.HoplitePartyIntegration.observeConnected(party.presenceObservedAt());
		}
		boolean permissionChanged = info.canEdit() != party.canEdit();
		info = Info.fromApi(party, localFolderId);
		if (!"active".equals(party.status())) {
			ensureLocalShell(party.owner(), combinedRoster(party), Info.logicalOwner(party));
			info = Info.fromApi(party, localFolderId);
			return;
		}
		SharingPlayerIdentities.remember(party.owner(), party.ownerUuid(), party.memberUuids());
		if (party.folder() == null) {
			if (party.canCoordinate() && !updatePending) {
				Waypoint folder = localFolderId != null ? WaypointsClient.waypointManager.getById(localFolderId) : null;
				if (folder == null || folder.getType() != Waypoint.Type.FOLDER) {
					folder = WaypointsClient.waypointManager.createEmptyFolder(DEFAULT_FOLDER_NAME, PARTY_COLOR);
					localFolderId = folder.getId();
				}
				localContextEpoch = party.contextEpoch();
				localRevision = party.revision();
				JsonObject payload = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId);
				localPayloadHash = WaypointSharingCodec.hash(payload);
				refreshTransientIds();
				publish(client, token, context, party, payload);
			}
			info = Info.fromApi(party, localFolderId);
			return;
		}
		String remoteHash = WaypointSharingCodec.hash(party.folder());
		Waypoint localFolder = localFolderId != null ? WaypointsClient.waypointManager.getById(localFolderId) : null;
		if (localFolder == null) {
			String imported = WaypointSharingCodec.replaceSharedFolder(WaypointsClient.waypointManager, null, party.folder());
			if (imported != null) {
				localFolderId = imported;
				normalizeLocalPartyFolderName();
				localContextEpoch = party.contextEpoch();
				localRevision = party.revision();
				setGuestLock(party.canEdit());
				localPayloadHash = localSnapshotHash();
				edits.acknowledged(party.partyId(), party.contextEpoch(), WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId));
				refreshTransientIds();
				timing.applied(client, party);
				trace("applied", party.revision(), readRequest, 0L, 0L);
			}
			info = Info.fromApi(party, localFolderId);
			return;
		}
		setGuestLock(party.canEdit());
		// Concurrent reads can describe the folder before our acknowledged write.
		// Keep roster information, but never roll back that write or queued local edits.
		if (party.revision() < localRevision) {
			refreshTransientIds();
			info = Info.fromApi(party, localFolderId);
			return;
		}
		if (party.revision() > localRevision || permissionChanged) {
			replaceWithRemote(party, remoteHash, readRequest);
		} else if (party.canEdit()) {
			JsonObject localPayload = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId);
			String localHash = WaypointSharingCodec.hash(localPayload);
			if (!localHash.equals(localPayloadHash) && !updatePending) {
				publish(client, token, context, party, localPayload);
			}
		} else if (!localSnapshotHash().equals(localPayloadHash)) {
			replaceWithRemote(party, remoteHash, readRequest);
		}
		refreshTransientIds();
		info = Info.fromApi(party, localFolderId);
	}

	private void publish(
		Minecraft client,
		String token,
		SharingWorldContext context,
		SharingApiClient.WaypointParty party,
		JsonObject payload
	) {
		if (api.retryAfterMillis(token) > 0) { uploads.changed(System.currentTimeMillis()); return; }
		SharingEditAttribution.annotateLocalChanges(payload, SharingEditAttribution.localUsername());
		String payloadHash = WaypointSharingCodec.hash(payload);
		observeQueue(System.currentTimeMillis());
		updatePending = true;
		long queuedMs = uploads.queuedMs(System.currentTimeMillis());
		diagnostics.uploading(queuedMs);
		long uploadRequest = diagnostics.uploadId();
		trace("upload_started", localRevision, uploadRequest, queuedMs, 0L);
		uploads.consumed();
		String expectedFolderId = localFolderId;
		long expectedLifecycle = lifecycleGeneration;
		PartyTimingDiagnostics.Upload upload = timing.begin(payload, queuedMs);
		api.updateParty(token, context, party.partyId(), party.contextEpoch(), localRevision, upload.folder())
			.whenComplete((revision, error) -> {
				long elapsedMs = upload.elapsedMs();
				long completedAtNanos = System.nanoTime();
				client.execute(() -> {
					if (expectedLifecycle != lifecycleGeneration) return;
					updatePending = false;
					observeQueue(System.currentTimeMillis());
					diagnostics.completed(elapsedMs, java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - completedAtNanos),
						error == null ? revision : -1L);
					trace(error == null ? "upload_acknowledged" : "upload_failed", error == null ? revision : -1L,
						uploadRequest, elapsedMs, java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - completedAtNanos));
					if (error == null && party.partyId().equals(info.partyId())
						&& expectedFolderId != null && expectedFolderId.equals(localFolderId)) {
						localRevision = revision;
						localContextEpoch = party.contextEpoch();
						localPayloadHash = payloadHash;
						edits.acknowledged(party.partyId(), party.contextEpoch(), payload);
						timing.acknowledged(client, upload, elapsedMs, revision);
						refreshes.afterSuccessfulUpload();
						publishQueued(client, token, context, System.currentTimeMillis());
					}
					if (SharingRetryBackoff.rejectedBeforeCommit(error)) {
						uploads.failed(error, System.currentTimeMillis());
						refreshes.afterThrottledUpload();
					} else if (error != null) {
						// A read already in flight may predate this conflict; require a fresh one.
						refreshes.invalidate();
						syncPending = false;
						refreshBeforeUpload = true;
						nextSyncAt = 0L;
					}
				});
			});
	}

	private void replaceWithRemote(SharingApiClient.WaypointParty party, String remoteHash, long readRequest) {
		JsonObject local = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId);
		if (party.canEdit()) SharingEditAttribution.annotateLocalChanges(local, SharingEditAttribution.localUsername());
		JsonObject rebased = party.canEdit() ? edits.rebase(party.partyId(), party.contextEpoch(), local, party.folder()) : null;
		String imported = WaypointSharingCodec.replaceSharedFolder(WaypointsClient.waypointManager, localFolderId, party.folder());
		if (imported == null) return;
		localFolderId = imported;
		normalizeLocalPartyFolderName();
		localContextEpoch = party.contextEpoch();
		localRevision = party.revision();
		setGuestLock(party.canEdit());
		JsonObject received = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId);
		localPayloadHash = WaypointSharingCodec.hash(received);
		edits.acknowledged(party.partyId(), party.contextEpoch(), received);
		if (rebased != null) {
			WaypointSharingCodec.replaceSharedFolder(WaypointsClient.waypointManager, localFolderId, rebased);
			normalizeLocalPartyFolderName();
			setGuestLock(party.canEdit());
			if (!localSnapshotHash().equals(localPayloadHash)) {
				uploads.changed(System.currentTimeMillis());
				trace("edits_rebased", party.revision(), readRequest, 0L, 0L);
			}
		}
		timing.applied(Minecraft.getInstance(), party);
		trace("applied", party.revision(), readRequest, 0L, 0L);
	}

	private void adoptLocalParty(SharingApiClient.WaypointParty party, String folderId, JsonObject payload) {
		latestParty = party;
		knownPartyServerKey = party.serverKey();
		localFolderId = folderId;
		localContextEpoch = party.contextEpoch();
		localRevision = party.revision();
		localPayloadHash = WaypointSharingCodec.hash(payload);
		edits.acknowledged(party.partyId(), party.contextEpoch(), payload);
		setGuestLock(party.canEdit());
		refreshTransientIds();
		info = Info.fromApi(party, folderId);
		nextSyncAt = 0L;
	}

	private static List<String> combinedRoster(SharingApiClient.WaypointParty party) {
		java.util.ArrayList<String> result = new java.util.ArrayList<>();
		if (party.owner() != null && !party.owner().isBlank()) result.add(party.owner());
		for (String member : party.members()) {
			if (result.stream().noneMatch(value -> value.equalsIgnoreCase(member))) result.add(member);
		}
		return List.copyOf(result);
	}

	private void normalizeLocalPartyFolderName() {
		Waypoint folder = localFolderId != null ? WaypointsClient.waypointManager.getById(localFolderId) : null;
		if (folder != null && "Party Sync".equals(folder.getName())) folder.setName(DEFAULT_FOLDER_NAME);
	}

	private String localSnapshotHash() {
		return WaypointSharingCodec.hash(WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId));
	}

	private void setGuestLock(boolean owned) {
		Waypoint folder = localFolderId != null ? WaypointsClient.waypointManager.getById(localFolderId) : null;
		if (folder != null) folder.setLocked(false);
	}

	private void clearLocalFolder() {
		edits.clear();
		if (localFolderId != null) WaypointSharingCodec.removeFolderTree(WaypointsClient.waypointManager, localFolderId);
		localFolderId = null;
		localContextEpoch = 0L;
		localRevision = 0L;
		localPayloadHash = "";
		synchronized (this) {
			transientIds.clear();
		}
		dimensionSnapshots.clear();
	}

	private void refreshTransientIds() {
		if (localFolderId == null || WaypointsClient.waypointManager.getById(localFolderId) == null) return;
		Set<String> current = WaypointSharingCodec.containerTreeIds(WaypointsClient.waypointManager, localFolderId);
		synchronized (this) {
			transientIds.clear();
			transientIds.addAll(current);
		}
	}

	private static String message(Throwable error) {
		if (SharingRetryBackoff.isThrottled(error)) return SharingFailureMessages.message(error);
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		if (cause instanceof SharingApiClient.SharingApiException apiError) {
			return switch (apiError.errorCode()) {
				case "paid_plan_required" -> "A paid Patreon plan is required to host a Party Folder.";
				case "already_in_party" -> "That player already belongs to a Party Folder.";
				case "party_full" -> "This Party Folder is full.";
				case "player_not_in_world", "member_not_in_world" -> "That player is not in your current world.";
				case "player_not_on_server", "member_not_on_server" -> "That username is not signed in to sharing on this server.";
				case "edit_permission_required" -> "Your party access is view only. Refreshing permissions.";
				case "member_not_found" -> "That player is no longer in the party.";
				case "owner_required" -> "Only the party host can do that.";
				case "party_context_changed" -> "The party moved worlds; syncing the new lobby.";
				default -> "The Party Folder service could not complete that request.";
			};
		}
		return "Could not reach the Party Folder service.";
	}

	/** The backend's error code, or "" when the failure did not carry one. */
	static String errorCodeOf(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		return cause instanceof SharingApiClient.SharingApiException apiError && apiError.errorCode() != null
			? apiError.errorCode() : "";
	}

	private static boolean isApiError(Throwable error, String code) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		return cause instanceof SharingApiClient.SharingApiException apiError && code.equals(apiError.errorCode());
	}

	private static <T> void complete(Minecraft client, Consumer<T> callback, T result) {
		if (callback == null) return;
		if (client != null) client.execute(() -> callback.accept(result));
		else callback.accept(result);
	}

	public record Info(
		String partyId,
		String owner,
		boolean owned,
		List<String> members,
		String status,
		long graceSeconds,
		String localFolderId,
		boolean ownerWwaypointsUser,
		boolean ownerPaid,
		boolean ownerConnected,
		boolean canEdit,
		java.util.Map<String, Boolean> memberPaid,
		java.util.Map<String, Boolean> memberConnected,
		boolean canCoordinate,
		boolean localOnly
	) {
		public Info(String partyId, String owner, boolean owned, List<String> members, String status,
			long graceSeconds, String localFolderId, boolean ownerPaid, boolean ownerConnected, boolean canEdit,
			java.util.Map<String, Boolean> memberPaid, java.util.Map<String, Boolean> memberConnected) {
			this(partyId, owner, owned, members, status, graceSeconds, localFolderId, true,
				ownerPaid, ownerConnected, canEdit, memberPaid, memberConnected, owned, false);
		}

		static Info none() {
			return new Info("", "", false, List.of(), "none", 0L, null, false, false, false, false,
				java.util.Map.of(), java.util.Map.of(), false, false);
		}

		static Info localShell(String owner, boolean owned, List<String> roster, String localFolderId) {
			SharingAuthService.Snapshot account = SharingAuthService.get().snapshot();
			return localShell(owner, owned, roster, localFolderId, account.minecraftUsername(), account.paid());
		}

		static Info localShell(String owner, boolean owned, List<String> roster, String localFolderId,
			String self, boolean selfPaid) {
			List<String> members = roster.stream().filter(value -> !value.equalsIgnoreCase(owner)).toList();
			boolean ownerIsSelf = self != null && owner.equalsIgnoreCase(self);
			boolean selfIsMember = self != null && members.stream().anyMatch(value -> value.equalsIgnoreCase(self));
			java.util.Map<String, Boolean> paid = selfIsMember ? java.util.Map.of(self, selfPaid) : java.util.Map.of();
			java.util.Map<String, Boolean> connected = selfIsMember ? java.util.Map.of(self, true) : java.util.Map.of();
			return new Info("local", owner, owned, members, "access_paused", 0L, localFolderId, ownerIsSelf,
				ownerIsSelf && selfPaid, ownerIsSelf, false, paid, connected, false, true);
		}

		static Info fromApi(SharingApiClient.WaypointParty party, String localFolderId) {
			return new Info(party.partyId(), party.owner(), logicalOwner(party), List.copyOf(party.members()),
				party.status(), party.graceSeconds(), localFolderId, party.ownerWwaypointsUser(),
				party.ownerPaid(), party.ownerConnected(),
				party.canEdit(), party.memberPaid(), party.memberConnected(), party.canCoordinate(), false);
		}

		static boolean logicalOwner(SharingApiClient.WaypointParty party) {
			return logicalOwner(party, SharingAuthService.get().snapshot().minecraftUsername());
		}

		static boolean logicalOwner(SharingApiClient.WaypointParty party, String localUsername) {
			return party.owned() && localUsername != null && party.owner() != null
				&& localUsername.equalsIgnoreCase(party.owner());
		}

		public boolean present() {
			return partyId != null && !partyId.isBlank() || localFolderId != null;
		}

		public boolean active() {
			return "active".equals(status);
		}

		/**
		 * Whether somebody is funding this party, regardless of who is asking.
		 *
		 * Distinct from {@link #active()} on purpose. active() also folds in
		 * whether the requester's own presence has registered on the party's
		 * network yet, so a member whose heartbeat has not landed sees
		 * "waiting_for_host" even though the party is perfectly well funded. The
		 * backend computes canEdit from the owner being paid, any active paid
		 * member, or a promotion, none of which depend on who is reading.
		 *
		 * Using active() to decide whether to ask for payment was why a guest in
		 * a party their friend had already powered was shown a prompt to power it
		 * again, while the friend's own client showed it powered.
		 */
		public boolean powered() {
			return canEdit;
		}

		Info withLocalFolderId(String value) {
			return new Info(partyId, owner, owned, members, status, graceSeconds, value, ownerWwaypointsUser, ownerPaid,
				ownerConnected, canEdit, memberPaid, memberConnected, canCoordinate, localOnly);
		}

		public Boolean memberPaidStatus(String username) {
			if (username == null) return null;
			return memberPaid.entrySet().stream()
				.filter(entry -> entry.getKey().equalsIgnoreCase(username))
				.map(java.util.Map.Entry::getValue).findFirst().orElse(null);
		}

		public Boolean memberConnectedStatus(String username) {
			if (username == null) return null;
			return memberConnected.entrySet().stream()
				.filter(entry -> entry.getKey().equalsIgnoreCase(username))
				.map(java.util.Map.Entry::getValue).findFirst().orElse(null);
		}
	}
}
