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
		return SettingsSearchVocabulary.keywords(pageLabel, section, label, description);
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
		boolean shortQuery = normalizedQuery != null && normalizedQuery.length() < 3;
		if (shortQuery && !wordPrefix(label, normalizedQuery)
			&& (normalizedQuery.length() == 1 || (!wordPrefix(section, normalizedQuery)
				&& !wordPrefix(pageName, normalizedQuery)))) return Integer.MIN_VALUE;

		if (whole.isEmpty()) {
			return Integer.MIN_VALUE;
		}

		int score = actionIsJump || shortQuery ? 0 : 140;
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
				score += 430;
			} else if (whole.contains(normalizedQuery)) {
				score += 250;
			}
		}

		int matchedTokens = 0;
		if (tokens != null) {
			for (String token : tokens) {
				if (token != null && !token.isBlank()) {
					if (isQueryFillerToken(token) && tokens.length > 1) {
						continue;
					}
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
						score += 130;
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

	private static boolean wordPrefix(String text, String query) {
		for (String word : text.split(" ")) {
			if ((query.length() > 1 || !isQueryFillerToken(word)) && word.startsWith(query)) return true;
		}
		return false;
	}

	private static boolean isQueryFillerToken(String token) {
		return switch (token) {
			case "a", "an", "the",
				"i", "me", "my",
				"to", "for", "of", "in", "with",
				"is", "are", "be",
				"how", "do", "does", "where",
				"find", "search", "look",
				"make", "change", "set",
				"setting", "settings", "option", "options",
				"want", "need", "please",
				"this", "that", "it" -> true;
			default -> false;
		};
	}
}
