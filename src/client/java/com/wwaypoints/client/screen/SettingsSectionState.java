package com.wwaypoints.client.screen;

/** Disclosure motion state; changing motion preferences also settles an in-flight fold. */
final class SettingsSectionState {
	static final long DURATION_MS = 180L;
	static final int COLLAPSED_HEIGHT = 19;
	private boolean expanded = true;
	private float from = 1.0F;
	private long startedAt;
	private boolean moving;

	SettingsSectionState() { this(true); }
	SettingsSectionState(boolean expanded) { this.expanded = expanded; }

	boolean expanded() { return expanded; }

	float reveal(long now, boolean animate) {
		float target = expanded ? 1.0F : 0.0F;
		if (!moving) return target;
		if (!animate || now - startedAt >= DURATION_MS) {
			moving = false;
			return target;
		}
		float t = Math.max(0.0F, Math.min(1.0F, (now - startedAt) / (float) DURATION_MS));
		float inv = 1.0F - t;
		return from + (target - from) * (1.0F - inv * inv * inv);
	}

	void toggle(long now, boolean animate) {
		from = reveal(now, animate);
		expanded = !expanded;
		startedAt = now;
		moving = animate;
	}

	void expand() {
		expanded = true;
		moving = false;
	}

	static int removedHeight(int fullHeight, float reveal) {
		return Math.round(Math.max(0, fullHeight - COLLAPSED_HEIGHT) * (1.0F - reveal));
	}
}
