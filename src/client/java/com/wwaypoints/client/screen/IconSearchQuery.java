package com.wwaypoints.client.screen;

/** Matches the words a player types, including names whose localized word order differs. */
final class IconSearchQuery {
	private IconSearchQuery() {}

	static boolean matches(String searchableLower, String queryLower) {
		if (queryLower == null || queryLower.isBlank()) return true;
		for (String term : queryLower.trim().split("\\s+")) {
			if (!searchableLower.contains(term)) return false;
		}
		return true;
	}
}
