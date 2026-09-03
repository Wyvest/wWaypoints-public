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
	private static final long SYNC_INTERVAL_MS = 2_000L;
	private static final int PARTY_COLOR = 0xB15AE9;
	private static final PartySyncService INSTANCE = new PartySyncService();

	private final SharingAuthService auth = SharingAuthService.get();
	private final SharingApiClient api = new SharingApiClient();
	private final Set<String> transientIds = new HashSet<>();
	private volatile Info info = Info.none();
	private long nextSyncAt;
	private boolean syncPending;
	private boolean updatePending;
	private String localFolderId;
	private long localContextEpoch;
	private long localRevision;
	private String localPayloadHash = "";

	private PartySyncService() {
	}

	public static PartySyncService get() {
		return INSTANCE;
	}

	public Info snapshot() {
		return info;
	}

	public synchronized Set<String> transientWaypointIds() {
		return Set.copyOf(transientIds);
	}

	void onWorldJoin() {
		localFolderId = null;
		localContextEpoch = 0L;
		localRevision = 0L;
		localPayloadHash = "";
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
		clearLocalFolder();
		info = Info.none();
	}

	void onLocalWaypointsChanged() {
		refreshTransientIds();
		nextSyncAt = 0L;
	}

	void tick(Minecraft client, SharingWorldContext context, String token) {
		if (client == null || context == null || token == null || token.isBlank()) return;
		long now = System.currentTimeMillis();
		if (syncPending || now < nextSyncAt) return;
		syncPending = true;
		nextSyncAt = now + SYNC_INTERVAL_MS;
		api.party(token, context).whenComplete((party, error) -> client.execute(() -> {
			syncPending = false;
			if (error == null) reconcile(client, token, context, party);
		}));
	}

	public void create(
		Waypoint seed,
		List<String> members,
		Consumer<WaypointSharingService.Result<String>> callback
	) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = SharingContextResolver.resolve(client);
		String token = auth.sessionToken();
		if (!auth.snapshot().paid()) {
			complete(client, callback, WaypointSharingService.Result.failure("A paid Patreon plan is required to host Party Sync."));
			return;
		}
		if (info.present()) {
			complete(client, callback, WaypointSharingService.Result.failure("You are already in a Party Sync group."));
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
		Waypoint folder = seed != null && seed.getType() == Waypoint.Type.FOLDER
			? seed : manager.createEmptyFolder("Party Sync", seed != null ? seed.getColor() : PARTY_COLOR);
		boolean createdFolder = folder != seed;
		if (folder == null || (createdFolder && seed != null && !canMoveIntoParty(seed))) {
			if (folder != null) manager.removeWaypoint(folder);
			complete(client, callback, WaypointSharingService.Result.failure("That waypoint cannot be placed in Party Sync."));
			return;
		}
		if (createdFolder && seed != null && manager.getById(seed.getId()) == null) {
			manager.removeWaypoint(folder);
			complete(client, callback, WaypointSharingService.Result.failure("Could not create the Party Sync folder."));
			return;
		}
		JsonObject payload = WaypointSharingCodec.snapshotFolder(manager, folder.getId());
		api.createParty(token, context, members != null ? members : List.of(), payload).whenComplete((party, error) ->
			client.execute(() -> {
				if (error == null) {
					if (createdFolder && seed != null) {
						manager.removeWaypointFromGroup(seed.getId());
						manager.removeWaypointFromFolder(seed.getId());
						manager.addMemberToFolder(folder, seed);
					}
					adoptLocalParty(party, folder.getId(), payload);
					if (createdFolder && seed != null) {
						JsonObject localPayload = WaypointSharingCodec.snapshotFolder(manager, folder.getId());
						publish(client, token, context, party, localPayload, WaypointSharingCodec.hash(localPayload));
					}
					WaypointsClient.saveWaypoints();
					complete(client, callback, WaypointSharingService.Result.success("Party Sync started."));
					return;
				}
				if (createdFolder) {
					manager.removeWaypoint(folder);
				}
				WaypointsClient.saveWaypoints();
				complete(client, callback, WaypointSharingService.Result.failure(message(error)));
			}));
	}

	private static boolean canMoveIntoParty(Waypoint waypoint) {
		return waypoint != null && waypoint.getType() != Waypoint.Type.FOLDER
			&& !waypoint.isDeathWaypoint() && !waypoint.isAutoSupplyDrop()
			&& !waypoint.isAutoPickWaypoint() && !WaypointsClient.isAutoPickWaypoint(waypoint);
	}

	public void invite(String username, Consumer<WaypointSharingService.Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = SharingContextResolver.resolve(client);
		Info current = info;
		if (!current.present() || !current.owned() || context == null) {
			complete(client, callback, WaypointSharingService.Result.failure("Only the party host can invite players."));
			return;
		}
		api.inviteParty(auth.sessionToken(), context, current.partyId(), username).whenComplete((ignored, error) -> {
			if (error == null) nextSyncAt = 0L;
			complete(client, callback, error == null
				? WaypointSharingService.Result.success(username + " was invited to the party.")
				: WaypointSharingService.Result.failure(message(error)));
		});
	}

	public void removeMember(String username, Consumer<WaypointSharingService.Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		Info current = info;
		if (!current.present() || !current.owned()) {
			complete(client, callback, WaypointSharingService.Result.failure("Only the party host can remove players."));
			return;
		}
		api.removePartyMember(auth.sessionToken(), current.partyId(), username).whenComplete((ignored, error) -> {
			if (error == null) nextSyncAt = 0L;
			complete(client, callback, error == null
				? WaypointSharingService.Result.success(username + " was removed from the party.")
				: WaypointSharingService.Result.failure(message(error)));
		});
	}

	public void leave(Consumer<WaypointSharingService.Result<String>> callback) {
		partyAction(false, callback);
	}

	public void disband(Consumer<WaypointSharingService.Result<String>> callback) {
		partyAction(true, callback);
	}

	private void partyAction(boolean disband, Consumer<WaypointSharingService.Result<String>> callback) {
		Minecraft client = Minecraft.getInstance();
		Info current = info;
		if (!current.present() || current.owned() != disband) {
			complete(client, callback, WaypointSharingService.Result.failure(disband
				? "Only the party host can disband the party." : "The party host must disband the party."));
			return;
		}
		var request = disband
			? api.disbandParty(auth.sessionToken(), current.partyId())
			: api.leaveParty(auth.sessionToken(), current.partyId());
		request.whenComplete((ignored, error) -> client.execute(() -> {
			if (error == null) {
				clearLocalFolder();
				info = Info.none();
			}
			complete(client, callback, error == null
				? WaypointSharingService.Result.success(disband ? "Party disbanded." : "You left the party.")
				: WaypointSharingService.Result.failure(message(error)));
		}));
	}

	private void reconcile(Minecraft client, String token, SharingWorldContext context, SharingApiClient.WaypointParty party) {
		if (party == null) {
			clearLocalFolder();
			info = Info.none();
			return;
		}
		info = Info.fromApi(party, localFolderId);
		if (!"active".equals(party.status())) {
			clearLocalFolder();
			info = Info.fromApi(party, null);
			return;
		}
		if (localContextEpoch != 0L && localContextEpoch != party.contextEpoch()) clearLocalFolder();
		if (party.folder() == null) {
			if (party.owned() && !updatePending) {
				Waypoint folder = WaypointsClient.waypointManager.createEmptyFolder("Party Sync", PARTY_COLOR);
				localFolderId = folder.getId();
				localContextEpoch = party.contextEpoch();
				localRevision = party.revision();
				JsonObject payload = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId);
				localPayloadHash = WaypointSharingCodec.hash(payload);
				refreshTransientIds();
				publish(client, token, context, party, payload, localPayloadHash);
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
				localContextEpoch = party.contextEpoch();
				localRevision = party.revision();
				localPayloadHash = remoteHash;
				setGuestLock(party.owned());
				refreshTransientIds();
			}
			info = Info.fromApi(party, localFolderId);
			return;
		}
		if (party.owned()) {
			JsonObject localPayload = WaypointSharingCodec.snapshotFolder(WaypointsClient.waypointManager, localFolderId);
			String localHash = WaypointSharingCodec.hash(localPayload);
			if (!localHash.equals(localPayloadHash) && !updatePending) {
				publish(client, token, context, party, localPayload, localHash);
			} else if (!remoteHash.equals(localPayloadHash) && party.revision() >= localRevision) {
				replaceWithRemote(party, remoteHash);
			}
		} else if (party.revision() > localRevision || !remoteHash.equals(localPayloadHash)) {
			replaceWithRemote(party, remoteHash);
		}
		refreshTransientIds();
		info = Info.fromApi(party, localFolderId);
	}

	private void publish(
		Minecraft client,
		String token,
		SharingWorldContext context,
		SharingApiClient.WaypointParty party,
		JsonObject payload,
		String payloadHash
	) {
		updatePending = true;
		String expectedFolderId = localFolderId;
		api.updateParty(token, context, party.partyId(), party.contextEpoch(), party.revision(), payload)
			.whenComplete((revision, error) -> client.execute(() -> {
				updatePending = false;
				if (error == null && expectedFolderId != null && expectedFolderId.equals(localFolderId)) {
					localRevision = revision;
					localContextEpoch = party.contextEpoch();
					localPayloadHash = payloadHash;
				}
				nextSyncAt = 0L;
			}));
	}

	private void replaceWithRemote(SharingApiClient.WaypointParty party, String remoteHash) {
		String imported = WaypointSharingCodec.replaceSharedFolder(WaypointsClient.waypointManager, localFolderId, party.folder());
		if (imported == null) return;
		localFolderId = imported;
		localContextEpoch = party.contextEpoch();
		localRevision = party.revision();
		localPayloadHash = remoteHash;
		setGuestLock(party.owned());
	}

	private void adoptLocalParty(SharingApiClient.WaypointParty party, String folderId, JsonObject payload) {
		localFolderId = folderId;
		localContextEpoch = party.contextEpoch();
		localRevision = party.revision();
		localPayloadHash = WaypointSharingCodec.hash(payload);
		setGuestLock(true);
		refreshTransientIds();
		info = Info.fromApi(party, folderId);
		nextSyncAt = 0L;
	}

	private void setGuestLock(boolean owned) {
		Waypoint folder = localFolderId != null ? WaypointsClient.waypointManager.getById(localFolderId) : null;
		if (folder != null) folder.setLocked(!owned);
	}

	private void clearLocalFolder() {
		if (localFolderId != null) WaypointSharingCodec.removeFolderTree(WaypointsClient.waypointManager, localFolderId);
		localFolderId = null;
		localContextEpoch = 0L;
		localRevision = 0L;
		localPayloadHash = "";
		synchronized (this) {
			transientIds.clear();
		}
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
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		if (cause instanceof SharingApiClient.SharingApiException apiError) {
			return switch (apiError.errorCode()) {
				case "paid_plan_required" -> "A paid Patreon plan is required to host Party Sync.";
				case "already_in_party" -> "That player is already in a Party Sync group.";
				case "party_full" -> "This Party Sync group is full.";
				case "player_not_in_world", "member_not_in_world" -> "That player is not in your current world.";
				case "owner_required" -> "Only the party host can do that.";
				case "party_context_changed" -> "The party moved worlds; syncing the new lobby.";
				default -> "The Party Sync service could not complete that request.";
			};
		}
		return "Could not reach the Party Sync service.";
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
		String localFolderId
	) {
		static Info none() {
			return new Info("", "", false, List.of(), "none", 0L, null);
		}

		static Info fromApi(SharingApiClient.WaypointParty party, String localFolderId) {
			return new Info(party.partyId(), party.owner(), party.owned(), List.copyOf(party.members()),
				party.status(), party.graceSeconds(), localFolderId);
		}

		public boolean present() {
			return partyId != null && !partyId.isBlank();
		}

		public boolean active() {
			return "active".equals(status);
		}
	}
}
