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
			serverKey = WorldContextResolver.sharingServerKey(client);
			worldKey = WaypointsClient.getCurrentWorldId();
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
				});
			}
		} catch (Throwable ignored) {
		}
		try {
			String self = client.getUser() != null ? client.getUser().getName() : null;
			if (validUsername(self)) names.add(self);
		} catch (Throwable ignored) {
		}
		List<String> result = new ArrayList<>(names);
		result.sort(Comparator.comparing(value -> value.toLowerCase(Locale.ROOT)));
		return result.size() <= 256 ? result : List.copyOf(result.subList(0, 256));
	}

	private static boolean validUsername(String value) {
		return value != null && value.matches("[A-Za-z0-9_]{3,16}");
	}
}
