package com.wwaypoints.client.compat;

import java.lang.ref.WeakReference;

/** Reproduces the screen/button/timing state kept by Minecraft's event-object mouse handler. */
final class LegacyDoubleClickTracker {
	static final long THRESHOLD_MS = 250L;

	private boolean hasHandledClick;
	private long lastHandledClickMs;
	private int lastHandledButton = -1;
	private WeakReference<Object> lastHandledScreen = new WeakReference<>(null);

	boolean isDoubleClick(long nowMs, int button, Object screen) {
		return hasHandledClick
			&& nowMs - lastHandledClickMs < THRESHOLD_MS
			&& lastHandledButton == button
			&& lastHandledScreen.get() == screen;
	}

	void recordHandledClick(long nowMs, int button, Object screen) {
		hasHandledClick = true;
		lastHandledClickMs = nowMs;
		lastHandledButton = button;
		lastHandledScreen = new WeakReference<>(screen);
	}
}
