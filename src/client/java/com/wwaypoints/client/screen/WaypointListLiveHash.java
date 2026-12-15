package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;

import java.util.function.LongSupplier;

final class WaypointListLiveHash {
	private static final long REFRESH_CHECK_INTERVAL_MS = 250L;
	private static final long UNINITIALIZED_HASH = Long.MIN_VALUE;

	private WaypointListLiveHash() {
	}

	static boolean isCheckDue(long now, long nextCheckAtMs) {
		return now >= nextCheckAtMs;
	}

	static long nextCheckAt(long now) {
		return now + REFRESH_CHECK_INTERVAL_MS;
	}

	static RefreshDecision evaluateChecked(long liveRefreshHash, LongSupplier currentHashSupplier) {
		long currentHash = currentHashSupplier.getAsLong();
		if (liveRefreshHash == UNINITIALIZED_HASH) {
			return new RefreshDecision(currentHash, false);
		}
		if (currentHash == liveRefreshHash) {
			return new RefreshDecision(liveRefreshHash, false);
		}
		return new RefreshDecision(currentHash, true);
	}

	static long compute(WaypointManager manager) {
		if (manager == null) {
			return 0L;
		}
		long hash = 0xCBF29CE484222325L;
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint == null) {
				continue;
			}
			// List rows retain the live object. A reload can reuse the same ID and visible values.
			hash = mix(hash, System.identityHashCode(waypoint));
			// IDs are immutable and the row identity above already distinguishes replacements.
			hash = mix(hash, java.util.Objects.hashCode(waypoint.getId()));
			hash = mix(hash, waypoint.getType() != null ? waypoint.getType().ordinal() : -1);
			hash = mix(hash, waypoint.getName());
			hash = mix(hash, waypoint.getColor());
			hash = mix(hash, waypoint.getX());
			hash = mix(hash, waypoint.getY());
			hash = mix(hash, waypoint.getZ());
			if (waypoint.isDynamicY()) hash = mix(hash, Double.doubleToLongBits(waypoint.getDynamicYOffset()));
			hash = mix(hash, waypoint.getIconId());
			hash = mix(hash, waypoint.isHidden() ? 1 : 0);
			hash = mix(hash, waypoint.isLocked() ? 1 : 0);
			hash = mix(hash, waypoint.getDisplayMode() != null ? waypoint.getDisplayMode().ordinal() : -1);
			hash = mix(hash, waypoint.getLabelType() != null ? waypoint.getLabelType().ordinal() : -1);
			hash = mix(hash, waypoint.getIconLabelMode() != null ? waypoint.getIconLabelMode().ordinal() : -1);
			String id = waypoint.getId();
			hash = mix(hash, manager.getGroupIdForWaypoint(id));
			hash = mix(hash, manager.getFolderIdForWaypoint(id));
			if (waypoint.getType() == null) continue;
			switch (waypoint.getType()) {
				case CLUMP -> {
					ClumpData clump = manager.getClumpData(id);
					if (clump != null) {
						hash = mix(hash, System.identityHashCode(clump));
						hash = mix(hash, clump.positionRevision());
						hash = mix(hash, clump.isOpen() ? 1 : 0);
					}
				}
				case GROUP -> {
					GroupData group = manager.getGroupData(id);
					if (group != null) hash = mixOrderedIds(hash, group.getMemberIds());
				}
				case FOLDER -> {
					FolderData folder = manager.getFolderData(id);
					if (folder != null) hash = mixOrderedIds(hash, folder.getMemberIds());
				}
				default -> { }
			}
		}
		return hash;
	}

	private static long mixOrderedIds(long hash, java.util.List<String> ids) {
		long out = mix(hash, ids != null ? ids.size() : 0);
		if (ids == null) return out;
		for (int i = 0; i < ids.size(); i++) out = mix(out, ids.get(i));
		return out;
	}

	private static long mix(long hash, String value) {
		if (value == null) {
			return (hash ^ 0x9E3779B97F4A7C15L) * 0x100000001B3L;
		}
		long out = hash;
		for (int i = 0; i < value.length(); i++) {
			out ^= value.charAt(i);
			out *= 0x100000001B3L;
		}
		return out;
	}

	private static long mix(long hash, long value) {
		long out = hash ^ value;
		out *= 0x100000001B3L;
		return out;
	}

	static final class RefreshDecision {
		private final long liveRefreshHash;
		private final boolean refreshNeeded;

		private RefreshDecision(long liveRefreshHash, boolean refreshNeeded) {
			this.liveRefreshHash = liveRefreshHash;
			this.refreshNeeded = refreshNeeded;
		}

		long liveRefreshHash() {
			return liveRefreshHash;
		}

		boolean refreshNeeded() {
			return refreshNeeded;
		}
	}
}







