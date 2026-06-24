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

	static String inferredKeywords(String pageLabel, String section, String label, String description) {
		String text = normalizeText(
			(pageLabel != null ? pageLabel : "")
				+ " " + (section != null ? section : "")
				+ " " + (label != null ? label : "")
				+ " " + (description != null ? description : "")
		);
		StringBuilder keywords = new StringBuilder();
		if (text.contains("import") || text.contains("load") || text.contains("open")) {
			keywords.append(" receive restore bring paste upload migrate move transfer from file clipboard ");
		}
		if (text.contains("export") || text.contains("save") || text.contains("saves")) {
			keywords.append(" send share backup copy download transfer to file clipboard ");
		}
		if (text.contains("clipboard")) {
			keywords.append(" copy paste copied send share receive ");
		}
		if (text.contains("file") || text.contains("wwaypoint") || text.contains("wsettings")) {
			keywords.append(" disk folder browse pick save open load backup restore ");
		}
		if (text.contains("preset") || text.contains("template")) {
			keywords.append(" save saved reusable library manage collection ");
		}
		if (text.contains("keybind") || text.contains("key") || text.contains("shortcut")) {
			keywords.append(" bind rebind controls hotkey button keyboard mouse ");
		}
		if (text.contains("color") || text.contains("colour")) {
			keywords.append(" hue rgb hex picker swatch tint shade ");
		}
		if (text.contains("waypoint") || text.contains("world") || text.contains("xaero")) {
			keywords.append(" point marker location coordinate coords migrate transfer share send receive ");
		}
		return keywords.toString().trim();
	}

	static int score(
		String label,
		String description,
		String section,
		String pageName,
		String keywords,
		boolean actionIsJump,
		int ordinal,
		String normalizedQuery,
		String[] tokens
	) {
		label = normalizeText(label);
		description = normalizeText(description);
		section = normalizeText(section);
		pageName = normalizeText(pageName);
		keywords = normalizeText(keywords);
		String whole = (label + " " + section + " " + pageName + " " + description + " " + keywords).trim();
		if (whole.isEmpty()) {
			return Integer.MIN_VALUE;
		}

		int score = actionIsJump ? 0 : 140;
		if (normalizedQuery != null && !normalizedQuery.isEmpty()) {
			if (label.equals(normalizedQuery)) {
				score += 1200;
			} else if (label.startsWith(normalizedQuery)) {
				score += 800;
			} else if (label.contains(normalizedQuery)) {
				score += 600;
			} else if (section.equals(normalizedQuery) || pageName.equals(normalizedQuery)) {
				score += 460;
			} else if (keywords.contains(normalizedQuery)) {
				score += 340;
			} else if (whole.contains(normalizedQuery)) {
				score += 250;
			}
		}

		int matchedTokens = 0;
		if (tokens != null) {
			for (String token : tokens) {
				if (token != null && !token.isBlank()) {
					boolean matched = false;
					if (label.equals(token)) {
						score += 420;
						matched = true;
					} else if (label.startsWith(token)) {
						score += 260;
						matched = true;
					} else if (label.contains(token)) {
						score += 180;
						matched = true;
					}

					if (section.contains(token)) {
						score += 90;
						matched = true;
					}

					if (pageName.contains(token)) {
						score += 90;
						matched = true;
					}

					if (description.contains(token)) {
						score += 70;
						matched = true;
					}

					if (keywords.contains(token)) {
						score += 110;
						matched = true;
					}

					if (!matched) {
						return Integer.MIN_VALUE;
					}

					matchedTokens++;
				}
			}
		}

		return matchedTokens == 0 && normalizedQuery != null && !normalizedQuery.isEmpty() ? Integer.MIN_VALUE : score - ordinal;
	}
}
