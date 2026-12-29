package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.level.storage.LevelResource;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public final class WorldContextResolver {
	private WorldContextResolver() {
	}

	public static String worldId(Minecraft client) {
		if (client == null) {
			return "default";
		}
		if (client.getCurrentServer() != null) {
			if (isRealmServer(client.getCurrentServer())) {
				return realmWorldId(client.getCurrentServer());
			}
			String lanWorldId = LanWorldSession.worldId(client);
			if (lanWorldId != null) return lanWorldId;
			return sanitizeId(client.getCurrentServer().ip);
		}
		if (client.getSingleplayerServer() != null) {
			String folder = singleplayerSaveFolderName(client);
			if (folder != null && !folder.isBlank()) {
				return sanitizeId("sp_" + folder);
			}
			try {
				if (client.getSingleplayerServer().getWorldData() != null) {
					return sanitizeId("sp_" + client.getSingleplayerServer().getWorldData().getLevelName());
				}
			} catch (Exception ignored) {
			}
		}
		return "local";
	}

	public static String sharingServerKey(Minecraft client) {
		if (client == null || client.getCurrentServer() == null || client.getCurrentServer().ip == null) {
			return null;
		}
		String value = client.getCurrentServer().ip.trim().toLowerCase(Locale.ROOT);
		return value.isEmpty() ? null : value;
	}

	/** For joining: first moves a world out of a waypoint folder that another world also uses. */
	public static WaypointStorage.WorldLocation joinWorldLocation(Minecraft client, String resolvedWorldId) {
		Path folder = singleplayerSaveFolder(client);
		if (folder != null) WaypointSaveSeparation.separateWorld(folder);
		else if (client != null && isRealmServer(client.getCurrentServer())) separateRealm(client.getCurrentServer());
		WaypointStorage.WorldLocation location = worldLocation(client, resolvedWorldId);
		return location.kind() == ModPaths.WorldKind.REALM
			? WaypointWorldLocationMigration.migrate(legacyRealmAddressLocation(client), location)
			: location;
	}

	public static WaypointStorage.WorldLocation worldLocation(Minecraft client, String resolvedWorldId) {
		String safe = ModPaths.sanitizeForFilename(resolvedWorldId);
		if (client == null) {
			return new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, safe);
		}
		if (client.getSingleplayerServer() != null) {
			Path folder = singleplayerSaveFolder(client);
			return folder != null
				? WaypointSaveSeparation.currentWorld(folder)
				: new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, safe);
		}
		if (client.getCurrentServer() != null) {
			if (isRealmServer(client.getCurrentServer())) {
				return realmWorldLocation(client.getCurrentServer());
			}
			return new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, safe);
		}
		return new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, safe);
	}

	public static String remoteAddressKey(Minecraft client) {
		try {
			if (client == null || client.getConnection() == null || client.getConnection().getConnection() == null) {
				return null;
			}
			SocketAddress address = client.getConnection().getConnection().getRemoteAddress();
			if (address instanceof InetSocketAddress inet) {
				String host = inet.getHostString();
				if (host == null || host.isBlank()) {
					host = inet.getAddress() != null ? inet.getAddress().getHostAddress() : null;
				}
				return host == null || host.isBlank()
					? null
					: host.toLowerCase(Locale.ROOT) + ":" + inet.getPort();
			}
			return address != null ? address.toString().toLowerCase(Locale.ROOT) : null;
		} catch (Throwable ignored) {
			return null;
		}
	}

	static String singleplayerSaveFolderName(Minecraft client) {
		Path folder = singleplayerSaveFolder(client);
		return folder != null ? folder.getFileName().toString() : null;
	}

	private static Path singleplayerSaveFolder(Minecraft client) {
		if (client == null || client.getSingleplayerServer() == null) {
			return null;
		}
		try {
			// getWorldPath fills an unsynchronized map owned by the server thread; racing it from the
			// client thread during a join can fail the join. The icon path is immutable state.
			Path root = client.getSingleplayerServer().getWorldScreenshotFile().map(Path::getParent).orElse(null);
			if (root == null) root = client.getSingleplayerServer().getWorldPath(LevelResource.ROOT);
			if (root == null) {
				return null;
			}
			Path normalized = root.toAbsolutePath().normalize();
			Path name = normalized.getFileName();
			if (name == null || name.toString().isBlank() || ".".equals(name.toString())) {
				normalized = normalized.getParent();
			}
			return normalized != null && normalized.getFileName() != null ? normalized : null;
		} catch (Throwable ignored) {
			return null;
		}
	}

	static boolean isRealmServer(Object serverData) {
		if (serverData == null) {
			return false;
		}
		//? if >=26.2 {
		if (serverData instanceof ServerData server) {
			return server.isRealm();
		}
		//?}
		for (String fieldName : List.of("isRealm", "realm")) {
			try {
				java.lang.reflect.Field field = serverData.getClass().getDeclaredField(fieldName);
				field.setAccessible(true);
				if (field.get(serverData) instanceof Boolean value && value) {
					return true;
				}
			} catch (Throwable ignored) {
			}
		}
		return false;
	}

	public static WaypointStorage.WorldLocation legacyRealmAddressLocation(Minecraft client) {
		if (client == null || client.getCurrentServer() == null || client.getCurrentServer().ip == null
			|| client.getCurrentServer().ip.isBlank()) {
			return null;
		}
		return new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, client.getCurrentServer().ip);
	}

	static String realmWorldId(ServerData server) {
		return sanitizeId("realm_" + realmStorageName(server));
	}

	static WaypointStorage.WorldLocation realmWorldLocation(ServerData server) {
		String name = realmStorageName(server);
		String id = RealmConnectionContext.idFor(server);
		return id != null
			? WaypointSaveSeparation.current(ModPaths.WorldKind.REALM, name, id)
			: new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, name);
	}

	/** Without an ID, or without a second Realm of that name, the folder by name stays in use. */
	static void separateRealm(ServerData server) {
		String id = RealmConnectionContext.idFor(server);
		if (id == null) return;
		String name = realmStorageName(server);
		WaypointSaveSeparation.separate(ModPaths.WorldKind.REALM, name, id, server.name,
			RealmConnectionContext.othersSharing(name, id), false);
	}

	private static String realmStorageName(ServerData server) {
		String name = server.name != null && !server.name.isBlank() ? server.name : server.ip;
		return ModPaths.sanitizeForFilename(name);
	}

	private static String sanitizeId(String value) {
		return value != null ? value.replaceAll("[^a-zA-Z0-9_.-]", "_") : "default";
	}
}
