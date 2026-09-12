package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Locale;

public final class ModPaths {
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");
	private static volatile Path gameDirOverrideForTests;

	public enum WorldKind {
		SINGLEPLAYER("Singleplayer"),
		SERVER("Servers"),
		REALM("Realms");

		private final String folderName;

		WorldKind(String folderName) {
			this.folderName = folderName;
		}

		public String folderName() {
			return folderName;
		}
	}

	private ModPaths() {
	}

	public static Path gameDir() {
		if (gameDirOverrideForTests != null) {
			return gameDirOverrideForTests;
		}
		Minecraft mc = Minecraft.getInstance();
		return mc != null ? mc.gameDirectory.toPath() : Path.of(".");
	}

	public static void setGameDirOverrideForTests(Path path) {
		gameDirOverrideForTests = path;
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

	/** New per-world root. Capitalization is intentional. */
	public static Path worldsRootDir() {
		return baseDir().resolve("Worlds");
	}

	public static Path worldDir(WorldKind kind, String safeName) {
		WorldKind k = kind != null ? kind : WorldKind.SINGLEPLAYER;
		String name = sanitizeForFilename(safeName);
		return worldsRootDir().resolve(k.folderName()).resolve(name);
	}

	public static String dimensionFileName(String dimensionId) {
		String id = (dimensionId == null || dimensionId.isBlank()) ? "minecraft:overworld" : dimensionId.trim().toLowerCase(Locale.ROOT);
		String sanitized = id.replace(':', '_').replace('/', '_').replaceAll("[^a-zA-Z0-9_.-]", "_");
		if (sanitized.isBlank()) {
			sanitized = "unknown";
		}
		return sanitized + ".json";
	}

	public static String sanitizeForFilename(String raw) {
		if (raw == null || raw.isBlank()) {
			return "default";
		}
		String s = raw.trim().replaceAll("[^a-zA-Z0-9_.-]", "_");
		return s.isBlank() ? "default" : s;
	}

	public static String shortHash(String raw) {
		if (raw == null) {
			return "00000000";
		}
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-1");
			byte[] out = md.digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
			StringBuilder sb = new StringBuilder(8);
			for (int i = 0; i < 4 && i < out.length; i++) {
				sb.append(String.format("%02x", out[i] & 0xFF));
			}
			return sb.toString();
		} catch (Exception e) {
			return Integer.toHexString(raw.hashCode());
		}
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
			//? if >=1.21 {
			Util.getPlatform().openPath(dir);
			//?} else {
			/*Util.getPlatform().openUri(dir.toUri());
			*///?}
		} catch (Throwable t) {
			LOGGER.warn("Failed to open Custom Icons folder {}", dir, t);
		}
	}

	/** Legacy location for client-wide config (older versions used `.minecraft/config`). */
	public static Path legacyConfigDir() {
		return gameDir().resolve("config");
	}
}
