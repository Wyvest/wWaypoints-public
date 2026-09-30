package com.wwaypoints.client.sharing;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.WorldContextResolver;
import com.wwaypoints.client.LanWorldIdentity;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

final class SharingContextResolver {
	private static Object levelIdentity;
	private static String instanceKey;

	private SharingContextResolver() {
	}

	/**
	 * How long a resolved context is reused.
	 *
	 * Resolving walks the tab list and the level's entities, builds a sorted name
	 * list and hashes the world, and several services each resolve once per tick,
	 * so the same answer was computed more than once for the same tick. One tick
	 * is 50ms; nothing this describes, a world, a dimension or who is visible,
	 * can change meaningfully inside that window.
	 */
	private static final long MEMO_MS = 50L;
	private static SharingWorldContext memo;
	private static long memoAt;

	static synchronized SharingWorldContext resolve(Minecraft client) {
		if (client == null || client.level == null) return null;
		if (levelIdentity != client.level || instanceKey == null) {
			levelIdentity = client.level;
			instanceKey = UUID.randomUUID().toString();
			memo = null;
		}
		long now = System.currentTimeMillis();
		if (memo != null && now - memoAt < MEMO_MS) return memo;
		EssentialSharingContextResolver.Identity essential = EssentialSharingContextResolver.resolve(client);
		String serverKey;
		String worldKey;
		if (essential != null) {
			serverKey = essential.serverKey();
			worldKey = essential.worldKey();
		} else {
			LanIdentity lan = lanIdentity(client);
			serverKey = lan != null ? lan.serverKey() : WorldContextResolver.sharingServerKey(client);
			worldKey = lan != null ? lan.worldKey() : WaypointsClient.getCurrentWorldId();
		}
		if (serverKey == null || worldKey == null) return null;
		memo = new SharingWorldContext(serverKey, worldKey, WaypointsClient.getActiveDimensionId(), instanceKey,
			visiblePlayers(client));
		memoAt = now;
		return memo;
	}

	static synchronized void reset() {
		levelIdentity = null;
		instanceKey = null;
		memo = null;
	}

	private static List<String> visiblePlayers(Minecraft client) {
		Set<String> names = new LinkedHashSet<>();
		try {
			if (client.getConnection() != null) {
				client.getConnection().getOnlinePlayers().forEach(player -> {
					String name = player.getProfile().name();
					if (validUsername(name)) names.add(name);
					if (player.getTabListDisplayName() != null) {
						String displayedName = player.getTabListDisplayName().getString();
						if (validUsername(displayedName)) names.add(displayedName);
					}
				});
			}
		} catch (Throwable ignored) {
		}
		try {
			if (client.level != null) {
				client.level.players().forEach(player -> {
					//? if >=1.21.9 {
					String name = player.getGameProfile().name();
					//?} else
					//String name = player.getGameProfile().getName();
					if (validUsername(name)) names.add(name);
					String displayedName = player.getName().getString();
					if (validUsername(displayedName)) names.add(displayedName);
				});
			}
		} catch (Throwable ignored) {
		}
		if (client.getUser() != null && validUsername(client.getUser().getName())) names.add(client.getUser().getName());
		com.wwaypoints.client.util.LocalPlayerIdentity.names(client).forEach(name -> addSelfAlias(names, name));
		List<String> result = new ArrayList<>(names);
		result.sort(Comparator.comparing(value -> value.toLowerCase(Locale.ROOT)));
		return result.size() <= 256 ? result : List.copyOf(result.subList(0, 256));
	}

	/**
	 * Compiled once rather than per call.
	 *
	 * String.matches compiles its pattern every time. This is asked twice for
	 * every player in the tab list and twice more for every entity in the level,
	 * inside a method that runs on the client tick, so on a populated server it
	 * was compiling the same expression thousands of times a second to answer a
	 * question whose pattern never changes.
	 */
	private static final java.util.regex.Pattern USERNAME =
		java.util.regex.Pattern.compile("[A-Za-z0-9_]{3,16}");

	private static boolean validUsername(String value) {
		return value != null && USERNAME.matcher(value).matches();
	}

	static String selfAlias(String visibleUsername) {
		return validUsername(visibleUsername) ? "self:" + visibleUsername : null;
	}

	private static void addSelfAlias(Set<String> names, String visibleUsername) {
		String alias = selfAlias(visibleUsername);
		if (alias != null) names.add(alias);
	}

	private static LanIdentity lanIdentity(Minecraft client) {
		try {
			if (client.getSingleplayerServer() != null && client.getSingleplayerServer().isPublished()) {
				String host = client.getUser() != null ? client.getUser().getName() : null;
				String world = client.getSingleplayerServer().getWorldData() != null
					? client.getSingleplayerServer().getWorldData().getLevelName() : null;
				return lanIdentity(host, world);
			}
		} catch (Throwable ignored) {
		}
		try {
			if (client.getCurrentServer() != null) {
				var server = client.getCurrentServer();
				if (!server.isLan() && !isLocalAddress(server.ip)) return null;
				var description = LanWorldIdentity.description(server.motd != null ? server.motd.getString() : null);
				if (description == null && server.isLan()) description = LanWorldIdentity.description(server.name);
				if (description != null) return lanIdentity(description.host(), description.world());
			}
		} catch (Throwable ignored) {
		}
		return null;
	}

	static LanIdentity lanIdentity(String host, String world) {
		if (!validUsername(host) || world == null || world.isBlank()) return null;
		String hostKey = host.toLowerCase(Locale.ROOT);
		String worldKey = world.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]+", "_");
		if (worldKey.isBlank()) return null;
		return new LanIdentity("lan:" + hostKey, "lan:" + hostKey + ":" + worldKey);
	}

	static boolean isLocalAddress(String address) {
		return LanWorldIdentity.localHost(address) != null;
	}

	static String unavailableMessage(Minecraft client) {
		return client != null && client.getSingleplayerServer() != null
			? "Open this world to LAN before starting a Party Folder."
			: "Join a multiplayer world before sharing.";
	}

	record LanIdentity(String serverKey, String worldKey) {
	}
}
