package com.wwaypoints.client.hoplite;

/** Exact Hoplite custom-font markers used to identify menus opened by background scans. */
final class HopliteMenuTitles {
	private static final char FRIENDS = '\ue28c';
	private static final char PARTY_EMPTY = '\ue2fa';
	private static final char PARTY_ROSTER = '\ue293';

	private HopliteMenuTitles() { }

	static boolean friends(String title) {
		return title != null && title.indexOf(FRIENDS) >= 0;
	}

	static boolean party(String title) {
		return title != null && (title.indexOf(PARTY_EMPTY) >= 0 || title.indexOf(PARTY_ROSTER) >= 0);
	}
}
