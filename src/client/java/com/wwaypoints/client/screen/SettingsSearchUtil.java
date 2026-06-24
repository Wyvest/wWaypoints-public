package com.wwaypoints.client.screen;

import java.util.Locale;

final class SettingsSearchUtil {
	private SettingsSearchUtil() {
	}

	static String normalizeQuery(String query) {
		return query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
	}

	static String normalizeText(String value) {
		if (value == null) {
			return "";
		}
		String lower = value.toLowerCase(Locale.ROOT);
		StringBuilder sb = new StringBuilder(lower.length());
		boolean lastSpace = true;

		for (int i = 0; i < lower.length(); i++) {
			char c = lower.charAt(i);
			if (Character.isLetterOrDigit(c)) {
				sb.append(c);
				lastSpace = false;
			} else if (!lastSpace) {
				sb.append(' ');
				lastSpace = true;
			}
		}

		return sb.toString().trim();
	}

	static String settingKey(String pageLabel, String section, String label) {
		return normalizeText((pageLabel != null ? pageLabel : "") + " " + (section != null ? section : "") + " " + (label != null ? label : ""));
	}
}
