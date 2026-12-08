package com.wwaypoints.client.screen;

import java.util.Arrays;
import java.util.List;

/**
 * A cheap fingerprint of what a ported list or details panel shows. The OneClient window polls
 * the classic screen each tick and redraws only when the fingerprint changes, instead of
 * redrawing on every tick while idle.
 */
final class WaypointListViewStamp {
	private WaypointListViewStamp() {
	}

	/**
	 * Changes whenever the classic list is rebuilt: {@code rebuildList} creates new entry
	 * objects, so their identities change even when the visible text stays the same.
	 */
	static long entries(List<ListEntry> entries) {
		if (entries == null) {
			return 0L;
		}
		long hash = entries.size();
		for (ListEntry entry : entries) {
			hash = hash * 31L + System.identityHashCode(entry);
		}
		return hash;
	}

	/** Combines an entry stamp with the other values the view draws, compared by value. */
	static long of(long entries, Object... parts) {
		return entries * 31L + Arrays.deepHashCode(parts);
	}
}
