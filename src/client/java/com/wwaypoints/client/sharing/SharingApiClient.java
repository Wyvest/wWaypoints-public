package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

final class SharingApiClient {
	private static final URI API = SharingBackend.endpoint("/api/v1/sharing/");
	static final URI EVENTS = SharingBackend.events();
	static final URI EVENTS_V2 = SharingBackend.eventsV2();
	static final URI STREAM = SharingBackend.stream();
	private final SharingHttpTransport transport;
	private static final Gson gson = new Gson();

	SharingApiClient() { this(SharingHttpTransport.production(API)); }
	SharingApiClient(URI base) { transport = new SharingHttpTransport(base); }
	SharingApiClient(SharingHttpTransport transport) { this.transport = transport; }
	long retryAfterMillis(String token) { return transport.retryAfterMillis(token); }
	void checkCooldown(String token) { transport.checkCooldown(token); }
	static void invalidateRequests() { SharingRetryBackoff.SHARED.invalidateRequests(); }

	CompletableFuture<Boolean> presence(String token, SharingWorldContext context) {
		return request(token, "presence", "POST", contextJson(context)).thenApply(response -> {
			requireSuccess(response, 200);
			return true;
		});
	}

	CompletableFuture<Void> disconnectPresence(String token, SharingWorldContext context) {
		return request(token, "presence/disconnect", "POST", contextJson(context)).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<List<Player>> players(String token, SharingWorldContext context) {
		return players(token, context, false);
	}

	CompletableFuture<List<Player>> players(String token, SharingWorldContext context, boolean network) {
		String query = "players?server_key=" + encode(context.serverKey()) + "&world_key=" + encode(context.worldKey()) + (network ? "&scope=network" : "");
		return request(token, query, "GET", null).thenApply(response -> {
			requireSuccess(response, 200);
			return parsePlayers(object(response));
		});
	}

	CompletableFuture<PlayerPresence> partyPlayers(String token, SharingWorldContext context, List<String> usernames) {
		String query = "players?server_key=" + encode(context.serverKey()) + "&world_key=" + encode(context.worldKey())
			+ "&scope=network&purpose=party&usernames=" + encode(String.join(",", usernames));
		return request(token, query, "GET", null).thenApply(response -> {
			requireSuccess(response, 200);
			return new PlayerPresence(parsePlayers(object(response)), response.presenceObservedAt());
		});
	}

	static List<Player> parsePlayers(JsonObject response) {
		JsonArray values = array(response, "players");
		List<Player> result = new ArrayList<>();
		if (values != null) for (JsonElement value : values) {
			JsonObject player = value.getAsJsonObject();
			List<String> aliases = new ArrayList<>();
			JsonArray rawAliases = array(player, "aliases");
			if (rawAliases != null) for (JsonElement alias : rawAliases) {
				if (alias.isJsonPrimitive() && alias.getAsJsonPrimitive().isString()
					&& alias.getAsString().matches("[A-Za-z0-9_]{3,16}")) aliases.add(alias.getAsString());
			}
			result.add(new Player(string(player, "username"), string(player, "uuid"),
				bool(player, "paid"), bool(player, "can_one_time_share"), List.copyOf(aliases)));
		}
		return List.copyOf(result);
	}

	record PlayerPresence(List<Player> players, java.util.Map<String, Long> observedAt) { }

	CompletableFuture<String> sendOneTime(String token, SharingWorldContext context, String username, JsonObject waypoint) {
		return sendOneTime(token, oneTimeBody(context, username, waypoint), java.util.UUID.randomUUID().toString(), false, 0)
			.thenApply(SendReceipt::deliveryId);
	}

	static JsonObject oneTimeBody(SharingWorldContext context, String username, JsonObject waypoint) {
		JsonObject body = contextJson(context);
		body.addProperty("target_username", username);
		body.add("waypoint", waypoint.deepCopy());
		return body;
	}

	CompletableFuture<CreditQuote> quoteOneTime(String token, JsonObject body) {
		return request(token, "one-time/quote", "POST", body).thenApply(response -> {
			requireCreditSuccess(response, 200, token);
			JsonObject payload = object(response);
			SharingCreditPolicy.accept(token, payload);
			return parseCreditQuote(payload);
		});
	}

	static CreditQuote parseCreditQuote(JsonObject value) {
		return new CreditQuote(SharingCreditPolicy.unlimited(value, Instant.now()) ? 0 : value.get("credits_required").getAsBigDecimal().intValueExact(), creditBalance(value),
			value.get("accepting").getAsBoolean(), string(value, "expires_at"), SharingCreditPolicy.enabled(value));
	}

	private static long creditBalance(JsonObject value) {
		long balance = value.get("balance").getAsBigDecimal().longValueExact();
		if (balance < 0) throw new IllegalArgumentException("Invalid credit balance");
		return balance;
	}

	CompletableFuture<SendReceipt> sendOneTime(String token, JsonObject payload, String requestId, boolean useCredits, int maxCredits) {
		JsonObject body = payload.deepCopy();
		body.addProperty("request_id", requestId);
		body.addProperty("use_credits", useCredits);
		body.addProperty("max_credits", maxCredits);
		return request(token, "one-time", "POST", body).thenApply(response -> {
			requireCreditSuccess(response, 201, token);
			JsonObject result = object(response);
			SharingCreditPolicy.accept(token, result);
			return new SendReceipt(string(result, "delivery_id"), creditBalance(result), result.get("credits_spent").getAsBigDecimal().intValueExact(), SharingCreditPolicy.enabled(result));
		});
	}

	private void requireCreditSuccess(SharingHttpTransport.Response response, int expected, String token) {
		try {
			requireSuccess(response, expected);
		} catch (SharingApiException error) {
			SharingCreditPolicy.rejected(token, error.errorCode());
			throw error;
		}
	}

	record CreditQuote(int creditsRequired, long balance, boolean accepting, String expiresAt, boolean creditsEnabled) {
		CreditQuote(int required, long balance, boolean accepting) { this(required, balance, accepting, "", true); }
		CreditQuote(int required, long balance, boolean accepting, String expiresAt) { this(required, balance, accepting, expiresAt, true); }
		CreditQuote {
			if (creditsRequired < 0 || balance < 0) throw new IllegalArgumentException("Invalid credit quote");
			if (expiresAt == null) expiresAt = "";
			if (!expiresAt.isEmpty()) Instant.parse(expiresAt);
		}
	}
	record SendReceipt(String deliveryId, long balance, int creditsSpent, boolean creditsEnabled) {
		SendReceipt(String deliveryId, long balance, int creditsSpent) { this(deliveryId, balance, creditsSpent, true); }
	}

	CompletableFuture<List<Invitation>> invitations(String token, SharingWorldContext context) {
		String query = "invitations?server_key=" + encode(context.serverKey())
			+ "&world_key=" + encode(context.worldKey())
			+ "&dimension_key=" + encode(context.dimensionKey());
		return request(token, query, "GET", null).thenApply(response -> {
			requireSuccess(response, 200);
			JsonArray values = array(object(response), "invitations");
			List<Invitation> result = new ArrayList<>();
			if (values != null) {
				for (JsonElement value : values) {
					JsonObject item = value.getAsJsonObject();
					JsonObject payload = item.has("payload") && item.get("payload").isJsonObject()
						? item.getAsJsonObject("payload") : null;
					result.add(new Invitation(string(item, "invitation_id"), string(item, "kind"),
						string(item, "direction"), string(item, "sender"), string(item, "recipient"),
						string(item, "sender_uuid"), string(item, "name"), string(item, "dimension_key"),
						instantMillis(item, "expires_at"), payload));
				}
			}
			return result;
		});
	}

	CompletableFuture<Void> cancelInvitation(String token, String invitationId, String kind, String targetUsername) {
		JsonObject body = new JsonObject();
		body.addProperty("invitation_id", invitationId);
		body.addProperty("kind", kind);
		body.addProperty("target_username", targetUsername);
		return request(token, "invitations/cancel", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<Void> respondInvitation(String token, String invitationId, String kind, boolean accept) {
		JsonObject body = new JsonObject();
		body.addProperty("invitation_id", invitationId);
		body.addProperty("kind", kind);
		body.addProperty("accept", accept);
		return request(token, "invitations/respond", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<SharedFolder> createFolder(
		String token,
		SharingWorldContext context,
		String name,
		List<String> members,
		JsonObject folder
	) {
		JsonObject body = contextJson(context);
		body.addProperty("name", name);
		body.add("members", gson.toJsonTree(members));
		body.add("folder", folder);
		return request(token, "folders/create", "POST", body).thenApply(response -> {
			requireSuccess(response, 201);
			return parseFolder(object(response));
		});
	}

	CompletableFuture<List<SharedFolder>> folders(String token, SharingWorldContext context) {
		String query = "folders?server_key=" + encode(context.serverKey()) + "&world_key=" + encode(context.worldKey()) + "&paged=true";
		return new SharedFolderPages(cursor -> request(token, query + (cursor.isEmpty() ? "" : "&cursor=" + encode(cursor)), "GET", null)
			.thenApply(response -> { requireSuccess(response, 200); return object(response); })).load();
	}

	CompletableFuture<Long> updateFolder(String token, String folderId, long revision, String name, JsonObject folder) {
		JsonObject body = new JsonObject();
		body.addProperty("folder_id", folderId);
		body.addProperty("base_revision", revision);
		body.addProperty("name", name);
		body.add("folder", folder);
		return request(token, "folders/update", "POST", body).thenApply(response -> {
			requireSuccess(response, 200);
			return object(response).get("revision").getAsLong();
		});
	}

	CompletableFuture<WaypointSharingService.CloudFolderListing> ownedFolders(String token) {
		return request(token, "folders/owned", "GET", null).thenApply(response -> {
			requireSuccess(response, 200);
			return parseCloudFolderListing(object(response));
		});
	}

	static WaypointSharingService.CloudFolderListing parseCloudFolderListing(JsonObject response) {
		int limit = response.has("limit") && !response.get("limit").isJsonNull() ? response.get("limit").getAsBigDecimal().intValueExact() : 1;
		if (limit < 1 || limit > 10) throw new IllegalArgumentException("Invalid shared folder limit");
		return new WaypointSharingService.CloudFolderListing(parseCloudFolders(response), limit);
	}

	static List<WaypointSharingService.CloudFolder> parseCloudFolders(JsonObject response) {
		List<WaypointSharingService.CloudFolder> result = new ArrayList<>();
		JsonArray values = array(response, "folders");
		if (values != null) for (JsonElement value : values) {
			JsonObject folder = value.getAsJsonObject();
			result.add(new WaypointSharingService.CloudFolder(string(folder, "folder_id"), string(folder, "name"),
				string(folder, "server_key"), string(folder, "world_key"), string(folder, "dimension_key")));
		}
		return List.copyOf(result);
	}

	CompletableFuture<Void> invite(String token, SharingWorldContext context, String folderId, String username) {
		JsonObject body = contextJson(context);
		body.addProperty("folder_id", folderId);
		body.addProperty("target_username", username);
		return request(token, "folders/invite", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<Void> removeMember(String token, String folderId, String username) {
		JsonObject body = new JsonObject();
		body.addProperty("folder_id", folderId);
		body.addProperty("target_username", username);
		return request(token, "folders/remove-member", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<Void> setFolderPermission(String token, String folderId, String username, boolean canEdit) {
		JsonObject body = new JsonObject();
		body.addProperty("folder_id", folderId);
		body.addProperty("target_username", username);
		body.addProperty("can_edit", canEdit);
		return request(token, "folders/permission", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<Void> stop(String token, String folderId) {
		JsonObject body = new JsonObject();
		body.addProperty("folder_id", folderId);
		return request(token, "folders/stop", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<Void> leaveFolder(String token, String folderId) {
		JsonObject body = new JsonObject();
		body.addProperty("folder_id", folderId);
		return request(token, "folders/leave", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<Void> disbandOwned(String token) {
		return request(token, "folders/disband-owned", "POST", new JsonObject()).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<WaypointParty> createParty(
		String token,
		SharingWorldContext context,
		String hostUsername,
		List<String> members,
		JsonObject folder
	) {
		JsonObject body = contextJson(context);
		body.addProperty("host_username", hostUsername);
		body.add("members", gson.toJsonTree(members));
		body.add("folder", folder);
		return request(token, "party/create", "POST", body).thenApply(response -> {
			requireSuccess(response, 201);
			return parseParty(object(response), response.presenceObservedAt(), response.warpClock());
		});
	}

	CompletableFuture<WaypointParty> party(String token, SharingWorldContext context) {
		String query = "party?server_key=" + encode(context.serverKey())
			+ "&world_key=" + encode(context.worldKey())
			+ "&dimension_key=" + encode(context.dimensionKey());
		return request(token, query, "GET", null).thenApply(response -> {
			requireSuccess(response, 200);
			JsonObject wrapper = object(response);
			return !wrapper.has("party") || wrapper.get("party").isJsonNull()
				? null : parseParty(wrapper.getAsJsonObject("party"), response.presenceObservedAt(), response.warpClock());
		});
	}

	CompletableFuture<Long> updateParty(
		String token,
		SharingWorldContext context,
		String partyId,
		long contextEpoch,
		long revision,
		JsonObject folder
	) {
		JsonObject body = contextJson(context);
		body.addProperty("party_id", partyId);
		body.addProperty("context_epoch", contextEpoch);
		body.addProperty("base_revision", revision);
		body.add("folder", folder);
		return request(token, "party/update", "POST", body).thenApply(response -> {
			requireSuccess(response, 200);
			return object(response).get("revision").getAsLong();
		});
	}

	CompletableFuture<Void> inviteParty(String token, SharingWorldContext context, String partyId, String username) {
		JsonObject body = contextJson(context);
		body.addProperty("party_id", partyId);
		body.addProperty("target_username", username);
		return request(token, "party/invite", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<Void> removePartyMember(String token, String partyId, String username) {
		JsonObject body = partyTargetBody(partyId, username);
		return request(token, "party/remove-member", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<PartyWarpState> partyWarpPolicy(String token, SharingWorldContext context, String partyId, boolean allow) {
		JsonObject body = partyWarpBody(context, partyId);
		body.addProperty("allow", allow);
		return request(token, "party/warp/policy", "POST", body).thenApply(response -> {
			requireSuccess(response, 200);
			return response.warpClock().localize(PartyWarpState.parse(object(response).getAsJsonObject("warp")));
		});
	}

	CompletableFuture<PartyWarpState> partyWarp(String token, SharingWorldContext context, String partyId) {
		return request(token, "party/warp", "POST", partyWarpBody(context, partyId)).thenApply(response -> {
			requireSuccess(response, 200);
			return response.warpClock().localize(PartyWarpState.parse(object(response).getAsJsonObject("warp")));
		});
	}

	CompletableFuture<Boolean> claimPartyWarp(String token, SharingWorldContext context, String partyId, String requestId) {
		JsonObject body = partyWarpBody(context, partyId);
		body.addProperty("request_id", requestId);
		return request(token, "party/warp/claim", "POST", body).thenApply(response -> {
			requireSuccess(response, 200);
			return bool(object(response), "claimed");
		});
	}

	static JsonObject partyWarpBody(SharingWorldContext context, String partyId) {
		JsonObject body = new JsonObject();
		body.addProperty("party_id", partyId);
		body.addProperty("server_key", context.serverKey());
		body.addProperty("instance_key", context.instanceKey());
		return body;
	}

	CompletableFuture<Void> transferParty(String token, String partyId, String username) {
		JsonObject body = partyTargetBody(partyId, username);
		return request(token, "party/transfer", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	static JsonObject partyTargetBody(String partyId, String username) {
		JsonObject body = new JsonObject();
		body.addProperty("party_id", partyId);
		body.addProperty("target_username", username);
		return body;
	}

	CompletableFuture<Void> leaveParty(String token, String partyId) {
		return partyAction(token, "party/leave", partyId);
	}

	CompletableFuture<List<PartyNotification>> partyNotifications(String token) {
		return request(token, "party/notifications", "GET", null).thenApply(response -> {
			requireSuccess(response, 200);
			return parsePartyNotifications(object(response));
		});
	}

	CompletableFuture<Void> acknowledgePartyNotification(String token, String notificationId) {
		JsonObject body = new JsonObject();
		body.addProperty("notification_id", notificationId);
		return request(token, "party/notifications/ack", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	static List<PartyNotification> parsePartyNotifications(JsonObject response) {
		List<PartyNotification> notifications = new ArrayList<>();
		JsonArray values = array(response, "notifications");
		if (values != null) for (JsonElement value : values) {
			JsonObject item = value.getAsJsonObject();
			notifications.add(new PartyNotification(string(item, "notification_id"), string(item, "party_id"),
				string(item, "owner"), string(item, "kind")));
		}
		return notifications;
	}

	record PartyNotification(String notificationId, String partyId, String owner, String kind) { }

	CompletableFuture<Void> disbandParty(String token, String partyId) {
		return partyAction(token, "party/disband", partyId);
	}

	private CompletableFuture<Void> partyAction(String token, String path, String partyId) {
		JsonObject body = new JsonObject();
		body.addProperty("party_id", partyId);
		return request(token, path, "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<SharingHttpTransport.Response> request(String token, String path, String method, JsonObject body) {
		try {
			com.wwaypoints.client.WaypointSharingSafety.validateRequest(body);
		} catch (IllegalArgumentException error) {
			return CompletableFuture.failedFuture(error);
		}
		return transport.request(token, path, method, body != null ? gson.toJson(body) : null);
	}

	static JsonObject contextJson(SharingWorldContext context) {
		JsonObject body = new JsonObject();
		body.addProperty("server_key", context.serverKey());
		body.addProperty("world_key", context.worldKey());
		body.addProperty("dimension_key", context.dimensionKey());
		body.addProperty("instance_key", context.instanceKey());
		body.add("visible_players", gson.toJsonTree(context.visiblePlayers()));
		return body;
	}

	JsonObject object(SharingHttpTransport.Response response) {
		JsonObject value = gson.fromJson(response.body(), JsonObject.class);
		if (value == null) {
			throw new SharingApiException(response.statusCode(), "invalid_response");
		}
		return value;
	}

	void requireSuccess(SharingHttpTransport.Response response, int expected) {
		if (response.statusCode() == expected) {
			return;
		}
		String error = "request_failed";
		try {
			error = string(object(response), "error");
		} catch (Exception ignored) {
		}
		throw new SharingApiException(response.statusCode(), error);
	}

	static SharedFolder parseFolder(JsonObject value) {
		List<String> members = new ArrayList<>();
		JsonArray values = array(value, "members");
		if (values != null) {
			for (JsonElement member : values) {
				members.add(member.getAsString());
			}
		}
		return new SharedFolder(string(value, "folder_id"), string(value, "owner"), string(value, "owner_uuid"), bool(value, "owned"),
			string(value, "server_key"), string(value, "world_key"), string(value, "dimension_key"),
			string(value, "name"), value.get("revision").getAsLong(), value.getAsJsonObject("folder"), members,
			bool(value, "owned") || bool(value, "can_edit"), partyPermissions(value), playerUuids(value));
	}

	static WaypointParty parseParty(JsonObject value) {
		return parseParty(value, java.util.Map.of());
	}

	static WaypointParty parseParty(JsonObject value, java.util.Map<String, Long> presenceObservedAt) {
		return parseParty(value, presenceObservedAt, PartyWarpClock.UNKNOWN);
	}

	static WaypointParty parseParty(JsonObject value, java.util.Map<String, Long> presenceObservedAt, PartyWarpClock warpClock) {
		List<String> members = new ArrayList<>();
		JsonArray values = array(value, "members");
		if (values != null) {
			for (JsonElement member : values) members.add(member.getAsString());
		}
		JsonObject folder = value.has("folder") && value.get("folder").isJsonObject()
			? value.getAsJsonObject("folder") : null;
		PartyTimingDiagnostics.Stamp timing = PartyTimingDiagnostics.extract(folder);
		return new WaypointParty(
			string(value, "party_id"), string(value, "owner"), string(value, "owner_uuid"), bool(value, "owned"),
			string(value, "server_key"), string(value, "world_key"), string(value, "dimension_key"),
			string(value, "instance_key"), longValue(value, "context_epoch"), longValue(value, "revision"),
			folder, members, string(value, "status"), longValue(value, "grace_seconds"),
			bool(value, "owner_wwaypoints_user"),
			bool(value, "owner_paid"),
			bool(value, "owner_connected"),
			bool(value, "can_edit"), bool(value, "can_coordinate"), playerUuids(value), playerPaid(value),
			playerConnected(value, members), presenceObservedAt, timing,
			warpClock.localize(PartyWarpState.parse(value.has("warp") && value.get("warp").isJsonObject() ? value.getAsJsonObject("warp") : null))
		);
	}

	private static java.util.Map<String, Boolean> partyPermissions(JsonObject value) {
		java.util.Map<String, Boolean> result = new java.util.HashMap<>();
		if (value.has("member_permissions") && value.get("member_permissions").isJsonObject()) {
			value.getAsJsonObject("member_permissions").entrySet().forEach(entry ->
				result.put(entry.getKey(), entry.getValue().isJsonPrimitive() && entry.getValue().getAsBoolean()));
		}
		return java.util.Map.copyOf(result);
	}

	private static java.util.Map<String, String> playerUuids(JsonObject value) {
		java.util.Map<String, String> result = new java.util.HashMap<>();
		if (value.has("member_uuids") && value.get("member_uuids").isJsonObject()) {
			value.getAsJsonObject("member_uuids").entrySet().forEach(entry -> {
				if (entry.getValue().isJsonPrimitive()) result.put(entry.getKey(), entry.getValue().getAsString());
			});
		}
		return java.util.Map.copyOf(result);
	}

	private static java.util.Map<String, Boolean> playerPaid(JsonObject value) {
		java.util.Map<String, Boolean> result = new java.util.HashMap<>();
		if (value.has("member_paid") && value.get("member_paid").isJsonObject()) {
			value.getAsJsonObject("member_paid").entrySet().forEach(entry ->
				result.put(entry.getKey(), entry.getValue().isJsonPrimitive() && entry.getValue().getAsBoolean()));
		}
		return java.util.Map.copyOf(result);
	}

	private static java.util.Map<String, Boolean> playerConnected(JsonObject value, List<String> members) {
		java.util.Map<String, Boolean> result = new java.util.HashMap<>();
		if (value.has("member_connected") && value.get("member_connected").isJsonObject()) {
			value.getAsJsonObject("member_connected").entrySet().forEach(entry ->
				result.put(entry.getKey(), entry.getValue().isJsonPrimitive() && entry.getValue().getAsBoolean()));
		} else if (members != null) {
			// Compatibility while older backend instances roll out.
			members.forEach(member -> result.put(member, true));
		}
		return java.util.Map.copyOf(result);
	}

	private static JsonArray array(JsonObject value, String key) {
		// Go's nil slices arrive as JSON null, including parties with only their host.
		JsonElement element = value.get(key);
		return element == null || element.isJsonNull() ? null : element.getAsJsonArray();
	}

	private static String string(JsonObject value, String key) {
		return value != null && value.has(key) && !value.get(key).isJsonNull() ? value.get(key).getAsString() : "";
	}

	private static boolean bool(JsonObject value, String key) {
		return value != null && value.has(key) && value.get(key).getAsBoolean();
	}

	private static long longValue(JsonObject value, String key) {
		return value != null && value.has(key) && !value.get(key).isJsonNull() ? value.get(key).getAsLong() : 0L;
	}

	private static long instantMillis(JsonObject value, String key) {
		String raw = string(value, key);
		if (raw.isBlank()) return 0L;
		try {
			return Instant.parse(raw).toEpochMilli();
		} catch (Exception ignored) {
			return 0L;
		}
	}

	private static String encode(String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8);
	}

	record Player(String username, String uuid, boolean paid, boolean canOneTimeShare, List<String> aliases) {
		Player(String username, String uuid, boolean paid, boolean canOneTimeShare) {
			this(username, uuid, paid, canOneTimeShare, List.of());
		}
	}

	record Invitation(String invitationId, String kind, String direction, String sender, String recipient, String senderUuid,
		String name, String dimensionKey, long expiresAtEpochMs, JsonObject payload) {
	}

	record SharedFolder(
		String folderId,
		String owner,
		String ownerUuid,
		boolean owned,
		String serverKey,
		String worldKey,
		String dimensionKey,
		String name,
		long revision,
		JsonObject folder,
		List<String> members,
		boolean canEdit,
		java.util.Map<String, Boolean> memberPermissions,
		java.util.Map<String, String> memberUuids
	) {
	}

	record WaypointParty(
		String partyId,
		String owner,
		String ownerUuid,
		boolean owned,
		String serverKey,
		String worldKey,
		String dimensionKey,
		String instanceKey,
		long contextEpoch,
		long revision,
		JsonObject folder,
		List<String> members,
		String status,
		long graceSeconds,
		boolean ownerWwaypointsUser,
		boolean ownerPaid,
		boolean ownerConnected,
		boolean canEdit,
		boolean canCoordinate,
		java.util.Map<String, String> memberUuids,
		java.util.Map<String, Boolean> memberPaid,
		java.util.Map<String, Boolean> memberConnected,
		java.util.Map<String, Long> presenceObservedAt,
		PartyTimingDiagnostics.Stamp timing,
		PartyWarpState warp
	) {
	}

	static final class SharingApiException extends RuntimeException {
		private final int statusCode;
		private final String errorCode;
		private final long retryAfterMillis;
		private final boolean locallyDeferred;

		SharingApiException(int statusCode, String errorCode) {
			this(statusCode, errorCode, 0);
		}

		SharingApiException(int statusCode, String errorCode, long retryAfterMillis) {
			this(statusCode, errorCode, retryAfterMillis, false);
		}

		SharingApiException(int statusCode, String errorCode, long retryAfterMillis, boolean locallyDeferred) {
			super(errorCode);
			this.statusCode = statusCode;
			this.errorCode = errorCode;
			this.retryAfterMillis = retryAfterMillis;
			this.locallyDeferred = locallyDeferred;
		}
		boolean locallyDeferred() { return locallyDeferred; }

		long retryAfterMillis() { return retryAfterMillis; }

		int statusCode() {
			return statusCode;
		}

		String errorCode() {
			return errorCode;
		}
	}
}
