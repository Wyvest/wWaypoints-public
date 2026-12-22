package com.wwaypoints.client.compat;

import java.lang.ref.WeakReference;

/** Reproduces the screen/button/timing state kept by Minecraft's event-object mouse handler. */
public final class LegacyDoubleClickTracker {
	static final long THRESHOLD_MS = 250L;

	private boolean hasHandledClick;
	private long lastHandledClickMs;
	private int lastHandledButton = -1;
	private WeakReference<Object> lastHandledScreen = new WeakReference<>(null);

	public boolean isDoubleClick(long nowMs, int button, Object screen) {
		return hasHandledClick
			&& nowMs - lastHandledClickMs < THRESHOLD_MS
			&& lastHandledButton == button
			&& lastHandledScreen.get() == screen;
	}

	public void recordHandledClick(long nowMs, int button, Object screen) {
		hasHandledClick = true;
		lastHandledClickMs = nowMs;
		lastHandledButton = button;
		lastHandledScreen = new WeakReference<>(screen);
	}
}
