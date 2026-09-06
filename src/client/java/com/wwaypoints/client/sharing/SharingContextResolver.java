package com.wwaypoints.client.sharing;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.WorldContextResolver;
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

	static synchronized SharingWorldContext resolve(Minecraft client) {
		if (client == null || client.level == null) return null;
		if (levelIdentity != client.level || instanceKey == null) {
			levelIdentity = client.level;
			instanceKey = UUID.randomUUID().toString();
		}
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
		return new SharingWorldContext(serverKey, worldKey, WaypointsClient.getActiveDimensionId(), instanceKey,
			visiblePlayers(client));
	}

	static synchronized void reset() {
		levelIdentity = null;
		instanceKey = null;
	}

	private static List<String> visiblePlayers(Minecraft client) {
		Set<String> names = new LinkedHashSet<>();
		try {
			if (client.getConnection() != null) {
				client.getConnection().getOnlinePlayers().forEach(player -> {
					String name = player.getProfile().getName();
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
					/*String name = player.getGameProfile().name();
					*///?} else
					String name = player.getGameProfile().getName();
					if (validUsername(name)) names.add(name);
					String displayedName = player.getName().getString();
					if (validUsername(displayedName)) names.add(displayedName);
				});
			}
		} catch (Throwable ignored) {
		}
		try {
			String self = client.getUser() != null ? client.getUser().getName() : null;
			if (validUsername(self)) names.add(self);
		} catch (Throwable ignored) {
		}
		try {
			if (client.player != null) {
				//? if >=1.21.9 {
				/*String visibleSelf = client.player.getGameProfile().name();
				*///?} else
				String visibleSelf = client.player.getGameProfile().getName();
				addSelfAlias(names, visibleSelf);
				addSelfAlias(names, client.player.getName().getString());
				if (client.getConnection() != null) {
					var selfInfo = client.getConnection().getPlayerInfo(client.player.getUUID());
					if (selfInfo != null) {
						//? if >=1.21.9 {
						/*addSelfAlias(names, selfInfo.getProfile().name());
						*///?} else
						addSelfAlias(names, selfInfo.getProfile().getName());
						if (selfInfo.getTabListDisplayName() != null) {
							addSelfAlias(names, selfInfo.getTabListDisplayName().getString());
						}
					}
				}
			}
		} catch (Throwable ignored) {
		}
		List<String> result = new ArrayList<>(names);
		result.sort(Comparator.comparing(value -> value.toLowerCase(Locale.ROOT)));
		return result.size() <= 256 ? result : List.copyOf(result.subList(0, 256));
	}

	private static boolean validUsername(String value) {
		return value != null && value.matches("[A-Za-z0-9_]{3,16}");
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
			if (client.getCurrentServer() != null && isLocalAddress(client.getCurrentServer().ip)) {
				String motd = client.getCurrentServer().motd != null ? client.getCurrentServer().motd.getString() : "";
				int separator = motd.indexOf(" - ");
				if (separator > 0) return lanIdentity(motd.substring(0, separator), motd.substring(separator + 3));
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
		if (address == null || address.isBlank()) return false;
		String host = address.trim().toLowerCase(Locale.ROOT);
		if (host.startsWith("[")) {
			int end = host.indexOf(']');
			if (end > 0) host = host.substring(1, end);
		} else {
			int colon = host.lastIndexOf(':');
			if (colon > 0 && host.indexOf(':') == colon) host = host.substring(0, colon);
		}
		if (host.equals("localhost") || host.equals("::1") || host.startsWith("127.")
			|| host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("fc")
			|| host.startsWith("fd") || host.startsWith("fe80:")) return true;
		String[] parts = host.split("\\.");
		if (parts.length != 4) return false;
		try {
			int first = Integer.parseInt(parts[0]);
			int second = Integer.parseInt(parts[1]);
			return first == 172 && second >= 16 && second <= 31
				|| first == 100 && second >= 64 && second <= 127;
		} catch (NumberFormatException ignored) {
			return false;
		}
	}

	static String unavailableMessage(Minecraft client) {
		return client != null && client.getSingleplayerServer() != null
			? "Open this world to LAN before starting a Party Folder."
			: "Join a multiplayer world before sharing.";
	}

	record LanIdentity(String serverKey, String worldKey) {
	}
}
