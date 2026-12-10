package com.wwaypoints.client.screen;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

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

	/**
	 * Changes when a row's right-edge marker would: a shared folder's access (owner, editor,
	 * viewer) can change live from another player without rebuilding the list.
	 */
	static long markers(List<ListEntry> entries, Function<ListEntry, Object> marker) {
		if (entries == null) {
			return 0L;
		}
		long hash = 1L;
		for (ListEntry entry : entries) {
			hash = hash * 31L + Objects.hashCode(marker.apply(entry));
		}
		return hash;
	}

	/** The marker classic draws for a row: shared-folder access, else whether it is locked. */
	static Object marker(ListEntry entry) {
		if (entry == null || entry.waypoint == null) return null;
		SharedFolderVisuals.Access access = SharedFolderVisuals.access(entry.waypoint);
		return access != null ? access : entry.waypoint.isLocked();
	}

	/**
	 * What a classic editor's editable state depends on besides waypoint data: each row's access
	 * marker and whether the current edit is locked. A member promoted to editor or demoted to
	 * viewer changes this without changing any waypoint.
	 */
	static long editAccess(List<ListEntry> entries, Function<ListEntry, Object> marker, boolean currentEditLocked) {
		return of(markers(entries, marker), currentEditLocked);
	}

	/** Combines an entry stamp with the other values the view draws, compared by value. */
	static long of(long entries, Object... parts) {
		return entries * 31L + Arrays.deepHashCode(parts);
	}
}
