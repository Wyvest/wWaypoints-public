package com.wwaypoints.client.util;

import net.minecraft.client.Minecraft;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Local server names are trusted only when attached to this player's own UUID. */
public final class LocalPlayerIdentity {
	private LocalPlayerIdentity() { }

	public static Set<String> names(Minecraft client) {
		Set<String> names = new LinkedHashSet<>();
		if (client == null) return names;
		if (client.getUser() != null) add(names, client.getUser().getName());
		if (client.player != null) {
			//? if >=1.21.9 {
			add(names, client.player.getGameProfile().name());
			//?} else {
			/*add(names, client.player.getGameProfile().getName());
			*///?}
			add(names, client.player.getName().getString());
			if (client.getConnection() != null) {
				var info = client.getConnection().getPlayerInfo(client.player.getUUID());
				if (info != null) {
					//? if >=1.21.9 {
					addProfile(names, client.player.getUUID(), info.getProfile().id(), info.getProfile().name(),
					//?} else {
					/*addProfile(names, client.player.getUUID(), info.getProfile().getId(), info.getProfile().getName(),
					*///?}
						info.getTabListDisplayName() == null ? null : info.getTabListDisplayName().getString());
				}
			}
		}
		return Set.copyOf(names);
	}

	static void addProfile(Set<String> names, UUID localId, UUID profileId, String profileName, String displayName) {
		if (localId == null || !localId.equals(profileId)) return;
		add(names, profileName);
		add(names, displayName);
	}

	private static void add(Set<String> names, String name) {
		if (name != null && name.matches("[A-Za-z0-9_]{3,16}")) names.add(name);
	}

	public static String canonicalSelf(String name) {
		Minecraft client = Minecraft.getInstance();
		return canonicalSelf(name, client == null || client.getUser() == null ? "" : client.getUser().getName(), names(client));
	}

	public static String canonicalSelf(String name, String authenticatedName, Set<String> localNames) {
		if (name == null || authenticatedName == null || authenticatedName.isBlank()) return name;
		return localNames.stream().anyMatch(name::equalsIgnoreCase) ? authenticatedName : name;
	}

	public static Set<String> keys(Minecraft client) {
		return names(client).stream().map(name -> name.toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.toSet());
	}
}
