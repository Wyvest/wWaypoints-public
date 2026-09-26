package com.wwaypoints.client.screen;

import java.util.concurrent.atomic.AtomicReference;

/**
 * A short notice shown in the corner of the screen.
 *
 * Purely informational. A toast never takes focus, never consumes input and
 * never pauses anything; it is drawn over whatever is already on screen and
 * disappears on its own. That is the whole contract, and it is why this holds
 * nothing but text, a severity and a deadline.
 *
 * Posting is thread-safe because the thing that posts most of these is the
 * sharing websocket, whose callbacks arrive on an HTTP client thread rather
 * than the game thread. Rendering only ever reads.
 */
public record UiToast(String text, UiToast.Level level, long postedAtMs, long lifetimeMs) {
	public enum Level {
		/** Something worked. Accent-coloured, short-lived. */
		GOOD,
		/** Something is temporarily wrong and is being retried. */
		WARN,
		/** Something has stopped working and needs the player to act. */
		BAD,
	}

	/** How long a successful notice stays up. Long enough to read, no longer. */
	public static final long GOOD_LIFETIME_MS = 4_000L;
	/** A warning lingers a little, since it usually explains a visible symptom. */
	public static final long WARN_LIFETIME_MS = 7_000L;
	/**
	 * A failure the player has to act on stays up much longer. It still expires:
	 * a notice welded to the screen forever is a worse outcome than one that has
	 * to be re-shown, and the message itself tells the player what to do.
	 */
	public static final long BAD_LIFETIME_MS = 20_000L;

	private static final AtomicReference<UiToast> CURRENT = new AtomicReference<>();

	/**
	 * Replaces whatever is showing.
	 *
	 * One slot rather than a queue on purpose. These describe the state of a
	 * single connection, so the newest is the only one that is still true, and
	 * stacking them would leave stale contradictions on screen.
	 */
	public static void post(String text, Level level, long nowMs) {
		if (text == null || text.isBlank()) return;
		CURRENT.set(new UiToast(text, level, nowMs, lifetimeFor(level)));
	}

	private static long lifetimeFor(Level level) {
		return switch (level) {
			case GOOD -> GOOD_LIFETIME_MS;
			case WARN -> WARN_LIFETIME_MS;
			case BAD -> BAD_LIFETIME_MS;
		};
	}

	/** The toast to draw, or null when nothing is showing or it has expired. */
	public static UiToast current(long nowMs) {
		UiToast toast = CURRENT.get();
		if (toast == null) return null;
		if (toast.expired(nowMs)) {
			// Compare-and-set so a toast posted between the read and here is kept.
			CURRENT.compareAndSet(toast, null);
			return null;
		}
		return toast;
	}

	public static void clear() { CURRENT.set(null); }

	public boolean expired(long nowMs) { return nowMs - postedAtMs >= lifetimeMs; }

	/** 0 at post time, 1 at expiry. Drives the fade and slide. */
	public float progress(long nowMs) {
		if (lifetimeMs <= 0L) return 1f;
		float elapsed = (float) (nowMs - postedAtMs) / lifetimeMs;
		// Not Math.clamp: that is Java 21, and the 1.20.x targets compile on 17.
		return Math.max(0f, Math.min(1f, elapsed));
	}
}
