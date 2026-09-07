package com.wwaypoints.client;

import java.util.concurrent.atomic.AtomicLong;

/** Tracks server-driven waypoint mutations that make whole-state undo snapshots unsafe. */
public final class WaypointDataRevision {
	private static final AtomicLong EXTERNAL_REVISION = new AtomicLong();

	private WaypointDataRevision() {
	}

	public static long externalRevision() {
		return EXTERNAL_REVISION.get();
	}

	public static void markExternalChange() {
		EXTERNAL_REVISION.incrementAndGet();
	}
}
