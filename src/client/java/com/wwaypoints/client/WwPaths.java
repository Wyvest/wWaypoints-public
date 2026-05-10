package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WwPaths {
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");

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

	/** Folder where users drop custom icon images for the Label Stylist. */
	public static Path customIconsDir() {
		return configDir().resolve("Custom Icons");
	}

	/** Creates the Custom Icons directory if it does not exist. Returns the path either way. */
	public static Path ensureCustomIconsDir() {
		Path dir = customIconsDir();
		try {
			Files.createDirectories(dir);
		} catch (IOException e) {
			LOGGER.warn("Failed to create Custom Icons directory at {}", dir, e);
		}
		return dir;
	}

	/** Opens the Custom Icons folder in the OS file manager. */
	public static void openCustomIconsInExplorer() {
		Path dir = ensureCustomIconsDir();
		try {
			Util.getPlatform().openPath(dir);
		} catch (Throwable t) {
			LOGGER.warn("Failed to open Custom Icons folder {}", dir, t);
		}
	}

	/** Legacy location for client-wide config (older versions used `.minecraft/config`). */
	public static Path legacyConfigDir() {
		return gameDir().resolve("config");
	}
}
