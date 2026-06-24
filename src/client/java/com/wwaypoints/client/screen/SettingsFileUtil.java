package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;

import java.nio.file.Path;
import java.util.Locale;

final class SettingsFileUtil {
	private SettingsFileUtil() {
	}

	static String suggestedSettingsFileName(Minecraft mc) {
		String base = "wwaypoints";
		try {
			String user = null;
			try {
				if (mc != null && mc.getUser() != null) {
					user = mc.getUser().getName();
				}
			} catch (Throwable ignored) {
			}
			if (user != null && !user.isBlank()) {
				String safe = user.replaceAll("[^a-zA-Z0-9_.-]", "_");
				if (!safe.isBlank()) {
					base = safe;
				}
			}
		} catch (Exception ignored) {
		}
		return base + ".wsettings";
	}

	static Path ensureExtension(Path path, String ext) {
		if (path == null) {
			return null;
		}
		if (ext == null || ext.isBlank()) {
			return path;
		}
		String name = path.getFileName() != null ? path.getFileName().toString() : "";
		String lower = name.toLowerCase(Locale.ROOT);
		String want = ext.toLowerCase(Locale.ROOT);
		return lower.endsWith(want) ? path : path.resolveSibling(name + ext);
	}
}
