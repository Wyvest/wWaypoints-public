package com.wwaypoints.client;

import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Session-only arrival feedback, independent of selection and saved waypoint appearance. */
public final class ReceivedWaypointHighlights {
	static final long PENDING_MILLIS = 5 * 60_000L;
	static final long ANIMATION_MILLIS = 4_000L;
	private static final Map<WaypointManager, Map<String, Arrival>> ARRIVALS = new WeakHashMap<>();

	private ReceivedWaypointHighlights() { }

	public static void mark(WaypointManager manager, Collection<String> ids) {
		mark(manager, ids, now());
	}

	static synchronized void mark(WaypointManager manager, Collection<String> ids, long now) {
		if (manager == null || ids == null || ids.isEmpty()) return;
		Map<String, Arrival> arrivals = ARRIVALS.computeIfAbsent(manager, ignored -> new HashMap<>());
		arrivals.entrySet().removeIf(entry -> entry.getValue().expired(now));
		for (String id : ids) {
			Waypoint waypoint = id != null ? manager.getById(id) : null;
			if (waypoint != null) arrivals.put(id, new Arrival(waypoint, now));
		}
	}

	public static float visibleStrength(WaypointManager manager, String id) {
		return visibleStrength(manager, id, now());
	}

	static synchronized float visibleStrength(WaypointManager manager, String id, long now) {
		Map<String, Arrival> arrivals = ARRIVALS.get(manager);
		Arrival arrival = arrivals != null ? arrivals.get(id) : null;
		if (arrival == null) return 0;
		if (arrival.expired(now) || arrival.waypoint.get() != manager.getById(id)) {
			arrivals.remove(id);
			return 0;
		}
		// Start only once the row is drawn, including children in a newly expanded folder.
		if (arrival.shownAt == Long.MIN_VALUE) arrival.shownAt = now;
		long elapsed = Math.max(0, now - arrival.shownAt);
		double fadeIn = Math.min(1.0, elapsed / 180.0);
		double fadeOut = Math.min(1.0, (ANIMATION_MILLIS - elapsed) / 1_200.0);
		double pulse = 0.78 + 0.22 * Math.cos(elapsed * Math.PI * 2 / 1_400.0);
		return (float) (fadeIn * fadeOut * pulse);
	}

	private static long now() {
		return System.nanoTime() / 1_000_000L;
	}

	private static final class Arrival {
		private final WeakReference<Waypoint> waypoint;
		private final long receivedAt;
		private long shownAt = Long.MIN_VALUE;

		private Arrival(Waypoint waypoint, long receivedAt) {
			this.waypoint = new WeakReference<>(waypoint);
			this.receivedAt = receivedAt;
		}

		private boolean expired(long now) {
			return shownAt == Long.MIN_VALUE ? now - receivedAt >= PENDING_MILLIS
				: now - shownAt >= ANIMATION_MILLIS;
		}
	}
}
