package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

final class SharingApiClient {
	private static final URI API = URI.create("https://backend.wsmoothie.com/api/v1/sharing/");
	private static final Duration TIMEOUT = Duration.ofSeconds(12);
	private final HttpClient client = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(8))
		.followRedirects(HttpClient.Redirect.NEVER)
		.build();
	private final Gson gson = new Gson();

	CompletableFuture<Boolean> presence(String token, SharingWorldContext context) {
		return request(token, "presence", "POST", contextJson(context)).thenApply(response -> response.statusCode() == 200);
	}

	CompletableFuture<List<Player>> players(String token, SharingWorldContext context) {
		String query = "players?server_key=" + encode(context.serverKey()) + "&world_key=" + encode(context.worldKey());
		return request(token, query, "GET", null).thenApply(response -> {
			requireSuccess(response, 200);
			JsonArray values = object(response).getAsJsonArray("players");
			List<Player> result = new ArrayList<>();
			if (values != null) {
				for (JsonElement value : values) {
					JsonObject player = value.getAsJsonObject();
					result.add(new Player(string(player, "username"), bool(player, "paid"), bool(player, "can_one_time_share")));
				}
			}
			return result;
		});
	}

	CompletableFuture<String> sendOneTime(String token, SharingWorldContext context, String username, JsonObject waypoint) {
		JsonObject body = contextJson(context);
		body.addProperty("target_username", username);
		body.addProperty("dimension_key", context.dimensionKey());
		body.add("waypoint", waypoint);
		return request(token, "one-time", "POST", body).thenApply(response -> {
			requireSuccess(response, 201);
			return string(object(response), "delivery_id");
		});
	}

	CompletableFuture<List<Invitation>> invitations(String token, SharingWorldContext context) {
		String query = "invitations?server_key=" + encode(context.serverKey())
			+ "&world_key=" + encode(context.worldKey())
			+ "&dimension_key=" + encode(context.dimensionKey());
		return request(token, query, "GET", null).thenApply(response -> {
			requireSuccess(response, 200);
			JsonArray values = object(response).getAsJsonArray("invitations");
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
		String query = "folders?server_key=" + encode(context.serverKey());
		return request(token, query, "GET", null).thenApply(response -> {
			requireSuccess(response, 200);
			JsonArray values = object(response).getAsJsonArray("folders");
			List<SharedFolder> result = new ArrayList<>();
			if (values != null) {
				for (JsonElement value : values) {
					result.add(parseFolder(value.getAsJsonObject()));
				}
			}
			return result;
		});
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

	CompletableFuture<Void> stop(String token, String folderId) {
		JsonObject body = new JsonObject();
		body.addProperty("folder_id", folderId);
		return request(token, "folders/stop", "POST", body).thenApply(response -> {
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
		List<String> members,
		JsonObject folder
	) {
		JsonObject body = contextJson(context);
		body.add("members", gson.toJsonTree(members));
		body.add("folder", folder);
		return request(token, "party/create", "POST", body).thenApply(response -> {
			requireSuccess(response, 201);
			return parseParty(object(response));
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
				? null : parseParty(wrapper.getAsJsonObject("party"));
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
		JsonObject body = new JsonObject();
		body.addProperty("party_id", partyId);
		body.addProperty("target_username", username);
		return request(token, "party/remove-member", "POST", body).thenApply(response -> {
			requireSuccess(response, 204);
			return null;
		});
	}

	CompletableFuture<Void> leaveParty(String token, String partyId) {
		return partyAction(token, "party/leave", partyId);
	}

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

	private CompletableFuture<HttpResponse<String>> request(String token, String path, String method, JsonObject body) {
		HttpRequest.Builder request = HttpRequest.newBuilder(API.resolve(path))
			.timeout(TIMEOUT)
			.header("Authorization", "Bearer " + token)
			.header("X-WSmoothie-Client", "wWaypoints")
			.header("Accept", "application/json");
		if (body != null) {
			request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(gson.toJson(body)));
		} else {
			request.method(method, HttpRequest.BodyPublishers.noBody());
		}
		return client.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private JsonObject contextJson(SharingWorldContext context) {
		JsonObject body = new JsonObject();
		body.addProperty("server_key", context.serverKey());
		body.addProperty("world_key", context.worldKey());
		body.addProperty("dimension_key", context.dimensionKey());
		body.addProperty("instance_key", context.instanceKey());
		body.add("visible_players", gson.toJsonTree(context.visiblePlayers()));
		return body;
	}

	private JsonObject object(HttpResponse<String> response) {
		JsonObject value = gson.fromJson(response.body(), JsonObject.class);
		if (value == null) {
			throw new SharingApiException(response.statusCode(), "invalid_response");
		}
		return value;
	}

	private void requireSuccess(HttpResponse<String> response, int expected) {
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

	private static SharedFolder parseFolder(JsonObject value) {
		List<String> members = new ArrayList<>();
		JsonArray values = value.getAsJsonArray("members");
		if (values != null) {
			for (JsonElement member : values) {
				members.add(member.getAsString());
			}
		}
		return new SharedFolder(string(value, "folder_id"), string(value, "owner"), bool(value, "owned"),
			string(value, "server_key"), string(value, "world_key"), string(value, "dimension_key"),
			string(value, "name"), value.get("revision").getAsLong(), value.getAsJsonObject("folder"), members);
	}

	private static WaypointParty parseParty(JsonObject value) {
		List<String> members = new ArrayList<>();
		JsonArray values = value.getAsJsonArray("members");
		if (values != null) {
			for (JsonElement member : values) members.add(member.getAsString());
		}
		JsonObject folder = value.has("folder") && value.get("folder").isJsonObject()
			? value.getAsJsonObject("folder") : null;
		return new WaypointParty(
			string(value, "party_id"), string(value, "owner"), bool(value, "owned"),
			string(value, "server_key"), string(value, "world_key"), string(value, "dimension_key"),
			string(value, "instance_key"), longValue(value, "context_epoch"), longValue(value, "revision"),
			folder, members, string(value, "status"), longValue(value, "grace_seconds")
		);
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

	record Player(String username, boolean paid, boolean canOneTimeShare) {
	}

	record Invitation(String invitationId, String kind, String direction, String sender, String recipient, String senderUuid,
		String name, String dimensionKey, long expiresAtEpochMs, JsonObject payload) {
	}

	record SharedFolder(
		String folderId,
		String owner,
		boolean owned,
		String serverKey,
		String worldKey,
		String dimensionKey,
		String name,
		long revision,
		JsonObject folder,
		List<String> members
	) {
	}

	record WaypointParty(
		String partyId,
		String owner,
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
		long graceSeconds
	) {
	}

	static final class SharingApiException extends RuntimeException {
		private final int statusCode;
		private final String errorCode;

		SharingApiException(int statusCode, String errorCode) {
			super(errorCode);
			this.statusCode = statusCode;
			this.errorCode = errorCode;
		}

		int statusCode() {
			return statusCode;
		}

		String errorCode() {
			return errorCode;
		}
	}
}
