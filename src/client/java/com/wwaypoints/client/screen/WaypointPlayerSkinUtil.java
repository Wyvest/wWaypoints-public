package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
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

	static boolean isLikelyDefaultRemoteSkin(PlayerSkin skin, UUID uuid, Minecraft mc) {
		if (skin == null) {
			return true;
		}
		if (uuid == null) {
			return false;
		}
		try {
			PlayerSkin fallback = DefaultPlayerSkin.get(uuid);
			if (fallback != null && fallback.body() != null && skin.body() != null && fallback.body().equals(skin.body())) {
				if (mc != null && mc.player != null && uuid.equals(mc.player.getUUID())) {
					return false;
				}
				return true;
			}
		} catch (Throwable ignored) {
		}
		return false;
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
