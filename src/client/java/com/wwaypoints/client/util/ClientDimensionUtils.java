package com.wwaypoints.client.util;

import java.util.Locale;
import net.minecraft.client.Minecraft;

/** Stateless normalization helpers for the client dimension context. */
public final class ClientDimensionUtils {
	private ClientDimensionUtils() {
	}

	public static String canonicalize(String raw) {
		if (raw == null || raw.isBlank()) {
			return "minecraft:overworld";
		}
		String id = raw.trim().toLowerCase(Locale.ROOT);
		if ("minecraft:the_nether".equals(id) || "minecraft:nether".equals(id) || "minecraft:game_nether".equals(id) || id.endsWith(":game_nether")) {
			return "minecraft:the_nether";
		}
		if ("minecraft:the_end".equals(id) || "minecraft:end".equals(id) || "minecraft:game_end".equals(id) || id.endsWith(":game_end")) {
			return "minecraft:the_end";
		}
		if ("minecraft:overworld".equals(id) || "minecraft:game_world".equals(id) || id.endsWith(":game_world")) {
			return "minecraft:overworld";
		}
		return id;
	}

	public static String resolve(Minecraft client) {
		if (client == null || client.level == null || client.level.dimension() == null) {
			return "minecraft:overworld";
		}
		try {
			return canonicalize(client.level.dimension().identifier().toString());
		} catch (Throwable ignored) {
			return "minecraft:overworld";
		}
	}
}
