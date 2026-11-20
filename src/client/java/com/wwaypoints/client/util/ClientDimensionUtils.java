package com.wwaypoints.client.util;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Resolves and normalizes the client dimension. */
public final class ClientDimensionUtils {
	private static final String OVERWORLD = "minecraft:overworld";
	private static volatile ResolvedDimension lastDimension;

	private ClientDimensionUtils() {
	}

	public static String canonicalize(String raw) {
		if (raw == null || raw.isBlank()) {
			return OVERWORLD;
		}
		String id = raw.trim().toLowerCase(Locale.ROOT);
		if ("minecraft:the_nether".equals(id) || "minecraft:nether".equals(id) || "minecraft:game_nether".equals(id) || id.endsWith(":game_nether")) {
			return "minecraft:the_nether";
		}
		if ("minecraft:the_end".equals(id) || "minecraft:end".equals(id) || "minecraft:game_end".equals(id) || id.endsWith(":game_end")) {
			return "minecraft:the_end";
		}
		if (OVERWORLD.equals(id) || "minecraft:game_world".equals(id) || id.endsWith(":game_world")) {
			return OVERWORLD;
		}
		return id;
	}

	public static String resolve(Minecraft client) {
		if (client == null || client.level == null) {
			return OVERWORLD;
		}
		try {
			var key = client.level.dimension();
			return resolveId(key != null ? key.identifier() : null);
		} catch (Throwable ignored) {
			return OVERWORLD;
		}
	}

	static String resolveId(Identifier identifier) {
		if (identifier == null) {
			return OVERWORLD;
		}
		ResolvedDimension last = lastDimension;
		if (last != null && identifier.equals(last.sourceId())) {
			return last.id();
		}
		String id = canonicalize(identifier.toString());
		lastDimension = new ResolvedDimension(identifier, id);
		return id;
	}

	private record ResolvedDimension(Identifier sourceId, String id) {
	}
}
