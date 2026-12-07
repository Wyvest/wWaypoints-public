package com.wwaypoints.client.screen;

import com.wwaypoints.client.DefaultLabelNameSanitizer;

final class SettingsValueUtil {
	private SettingsValueUtil() {
	}

	static String sanitizeDefaultNameInput(String raw) {
		return DefaultLabelNameSanitizer.sanitizeInput(raw);
	}

	static Integer parseStrictRgb(String hex) {
		if (hex == null) {
			return null;
		}
		String s = hex.trim();
		if (s.startsWith("#")) {
			s = s.substring(1);
		}
		if (s.length() != 6) {
			return null;
		}
		try {
			return Integer.parseInt(s, 16) & 0xFFFFFF;
		} catch (Exception ignored) {
			return null;
		}
	}
}
