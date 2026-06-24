package com.wwaypoints.client.screen;

final class SettingsValueUtil {
	private SettingsValueUtil() {
	}

	static String sanitizeDefaultNameInput(String raw) {
		if (raw == null) {
			return "";
		}
		String s = raw.trim();
		return !s.equalsIgnoreCase("<default name>") && !s.equalsIgnoreCase("<default empty>") ? s : "";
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

	static String formatDistanceForUi(int blocks) {
		int m = Math.max(0, blocks);
		if (m < 1000) {
			return m + "m";
		}
		if (m < 10000) {
			int tenths = (m + 50) / 100;
			int whole = tenths / 10;
			int frac = tenths % 10;
			return whole >= 10 ? "10K" : whole + "." + frac + "K";
		}
		if (m < 1000000) {
			return (m + 500) / 1000 + "K";
		}
		int tenths = (m + 50000) / 100000;
		int whole = tenths / 10;
		int frac = tenths % 10;
		return whole >= 10 ? whole + "M" : whole + "." + frac + "M";
	}
}
