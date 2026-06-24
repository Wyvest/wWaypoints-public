package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;

import java.nio.file.Path;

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
		return ExportFileUtil.ensureExtension(path, ext);
	}
}
