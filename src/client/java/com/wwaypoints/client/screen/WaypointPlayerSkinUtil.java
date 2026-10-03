package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
//? if >=1.20.2
import net.minecraft.client.resources.DefaultPlayerSkin;
//? if >=1.20.2
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.UUID;

final class WaypointPlayerSkinUtil {
	private WaypointPlayerSkinUtil() {
	}

	static UUID resolveLocalUuid(Minecraft mc) {
		if (mc == null) {
			return null;
		}
		if (mc.getUser() != null && mc.getUser().getProfileId() != null) {
			UUID fromUser = parseUuidOrNull(mc.getUser().getProfileId().toString());
			if (fromUser != null) {
				return fromUser;
			}
		}
		if (mc.player != null && mc.player.getUUID() != null) {
			return mc.player.getUUID();
		}
		return null;
	}

	//? if >=1.20.2 {
	/** A tab-list placeholder during lobby transfers must not hide an already resolved face. */
	static PlayerSkin preferAvailableSkin(PlayerSkin cached, PlayerSkin observed, UUID verified, UUID listed) {
		if (observed == null) return cached;
		boolean placeholder = isLikelyDefaultRemoteSkin(observed, verified, null)
			|| listed != null && isLikelyDefaultRemoteSkin(observed, listed, null);
		return placeholder && cached != null ? cached : observed;
	}

	static boolean isLikelyDefaultRemoteSkin(PlayerSkin skin, UUID uuid, Minecraft mc) {
		if (skin == null) {
			return true;
		}
		if (uuid == null) {
			return false;
		}
		try {
			PlayerSkin fallback = DefaultPlayerSkin.get(uuid);
			//? if >=1.21.9 {
			boolean matchesFallback = fallback != null && fallback.body() != null && skin.body() != null
				&& fallback.body().equals(skin.body());
			//?} else {
			/*boolean matchesFallback = fallback != null && fallback.texture() != null && skin.texture() != null
				&& fallback.texture().equals(skin.texture());
			*///?}
			if (matchesFallback) return true;
		} catch (Throwable ignored) {
		}
		return false;
	}
	//?}

	/** Offline/LAN UUIDs identify a server player, not a downloadable Mojang profile. */
	static UUID remoteProfileUuid(UUID verified, UUID listed) {
		if (verified != null && verified.version() != 3) return verified;
		return listed != null && listed.version() != 3 ? listed : null;
	}

	static boolean isLikelyMinecraftName(String raw) {
		if (raw == null || raw.isBlank()) {
			return false;
		}
		String trimmed = raw.trim();
		if (trimmed.length() < 3 || trimmed.length() > 16) {
			return false;
		}
		for (int i = 0; i < trimmed.length(); i++) {
			char c = trimmed.charAt(i);
			if (!(c == '_' || Character.isLetterOrDigit(c))) {
				return false;
			}
		}
		return true;
	}

	static UUID parseUuidOrNull(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String trimmed = raw.trim();
		try {
			return UUID.fromString(trimmed);
		} catch (Exception ignored) {
		}
		String undashed = trimmed.replace("-", "");
		if (undashed.length() == 32) {
			String dashed = undashed.replaceFirst(
				"([0-9a-fA-F]{8})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]{12})",
				"$1-$2-$3-$4-$5"
			);
			try {
				return UUID.fromString(dashed);
			} catch (Exception ignored) {
			}
		}
		return null;
	}
}
