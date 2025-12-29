package com.wwaypoints.client;

import net.minecraft.client.Minecraft;

import java.nio.file.Path;

public final class WwPaths {
	private WwPaths() {
	}

	public static Path gameDir() {
		Minecraft mc = Minecraft.getInstance();
		return mc != null ? mc.gameDirectory.toPath() : Path.of(".");
	}

	/** Base folder under the game dir for all wWaypoints data. */
	public static Path baseDir() {
		return gameDir().resolve("wwaypoints");
	}

	/** Client-wide settings, pinned icons, templates, etc. */
	public static Path configDir() {
		return baseDir().resolve("config");
	}

	/** Per-world/per-server waypoint storage. */
	public static Path worldsDir() {
		return baseDir().resolve("worlds");
	}

	/** Legacy location for client-wide config (older versions used `.minecraft/config`). */
	public static Path legacyConfigDir() {
		return gameDir().resolve("config");
	}
}

