package com.wwaypoints.client.screen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Resolves public Minecraft profile IDs for sharing rows that have no backend identity. */
final class MinecraftProfileLookup {
	private static final URI PROFILE_API = URI.create("https://api.mojang.com/users/profiles/minecraft/");
	private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(8);
	private static final HttpClient HTTP = HttpClient.newBuilder()
		.connectTimeout(REQUEST_TIMEOUT)
		.build();
	private static final ConcurrentMap<String, CompletableFuture<UUID>> LOOKUPS = new ConcurrentHashMap<>();

	private MinecraftProfileLookup() {
	}

	static UUID resolve(String username) {
		if (!WaypointPlayerSkinUtil.isLikelyMinecraftName(username)) {
			return null;
		}
		String normalized = username.trim().toLowerCase(Locale.ROOT);
		CompletableFuture<UUID> lookup = LOOKUPS.computeIfAbsent(normalized,
			ignored -> request(username.trim()));
		return lookup.getNow(null);
	}

	private static CompletableFuture<UUID> request(String username) {
		HttpRequest request = HttpRequest.newBuilder(PROFILE_API.resolve(username))
			.timeout(REQUEST_TIMEOUT)
			.GET()
			.build();
		return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
			.thenApply(response -> response.statusCode() == 200 ? parseUuid(response.body()) : null)
			.exceptionally(ignored -> null);
	}

	static UUID parseUuid(String body) {
		try {
			JsonObject profile = JsonParser.parseString(body).getAsJsonObject();
			return WaypointPlayerSkinUtil.parseUuidOrNull(profile.get("id").getAsString());
		} catch (RuntimeException ignored) {
			return null;
		}
	}
}
