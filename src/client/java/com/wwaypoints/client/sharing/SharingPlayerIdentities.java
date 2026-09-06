package com.wwaypoints.client.sharing;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Session cache of backend-verified Minecraft UUIDs used by sharing UI skins. */
public final class SharingPlayerIdentities {
	private static final Map<String, String> UUIDS = new ConcurrentHashMap<>();

	private SharingPlayerIdentities() { }

	static void remember(String owner, String ownerUuid, Map<String, String> members) {
		remember(owner, ownerUuid);
		if (members != null) members.forEach(SharingPlayerIdentities::remember);
	}

	public static void remember(String username, String uuid) {
		if (username != null && !username.isBlank() && uuid != null && !uuid.isBlank()) {
			UUIDS.put(username.toLowerCase(Locale.ROOT), uuid);
		}
	}

	public static String uuid(String username) {
		return username == null ? "" : UUIDS.getOrDefault(username.toLowerCase(Locale.ROOT), "");
	}
}
