package com.wwaypoints.client;

//? if !ornithe
import com.mojang.realmsclient.dto.RealmsServer;
import net.minecraft.client.multiplayer.ServerData;

/** Keeps the selected Realm's stable identity through the connection handshake. */
public final class RealmConnectionContext {
	private static volatile RealmInfo lastRealm;

	private RealmConnectionContext() { }

	//? if !ornithe {
	public static void remember(RealmsServer server) {
		if (server != null) {
			lastRealm = new RealmInfo(server.id, clean(server.name), clean(server.owner));
		}
	}
	//?}

	public static void clear() {
		lastRealm = null;
	}

	public static RealmInfo currentFor(ServerData serverData) {
		if (!WorldContextResolver.isRealmServer(serverData)) {
			return null;
		}
		RealmInfo info = lastRealm;
		if (info != null && info.matches(serverData.name)) {
			return info;
		}
		String name = clean(serverData.name);
		return name != null ? new RealmInfo(0L, name, null) : null;
	}

	public record RealmInfo(long id, String name, String owner) {
		public String storageName() {
			String base = name != null ? name : (id > 0L ? "realm_" + id : "realm");
			return owner != null
				? ModPaths.sanitizeForFilename(base + "_" + owner)
				: ModPaths.sanitizeForFilename(base);
		}

		private boolean matches(String serverName) {
			return name == null || serverName == null || name.equals(serverName);
		}
	}

	private static String clean(String value) {
		if (value == null) return null;
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}
}
