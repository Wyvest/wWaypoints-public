package com.wwaypoints.client.screen;

/** Monotonic, focus-aware demo playback. A restored window never consumes the missed time. */
final class MembershipCelebrationClock {
	static final double DURATION = 3.2;
	private final double duration;
	MembershipCelebrationClock() { this(DURATION); }
	MembershipCelebrationClock(double duration) { this.duration = duration; }
	private long previous;
	private boolean focused;
	private boolean playing;
	private double seconds;

	void reset() { playing = false; seconds = 0; previous = 0; focused = false; }
	void start() { reset(); playing = true; }
	boolean started() { return playing; }
	double seconds() { return seconds; }
	boolean finished() { return playing && seconds >= duration; }
	void advance(long now, boolean active) {
		if (playing && active && focused && previous != 0)
			seconds = Math.min(duration, seconds + Math.max(0, Math.min(0.1, (now - previous) / 1e9)));
		previous = now;
		focused = active;
	}
}
