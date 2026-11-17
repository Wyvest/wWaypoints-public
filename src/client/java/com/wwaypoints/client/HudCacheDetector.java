package com.wwaypoints.client;

/**
 * Notices when something is drawing the HUD less often than the game draws
 * frames, and says so once.
 *
 * <p>Waypoint labels are derived from the camera on the frame they are drawn, so
 * they are only as current as the HUD they live in. Lunar Client ships a
 * "HUD Caching" performance module enabled by default which redraws the HUD a
 * few times a second and re-blits the cached copy in between. Labels then
 * visibly trail the camera and the icons appear to update at a crawl, which is
 * what WWP-BR123, 126, 127, 128 and 133 all describe -- five separate reports
 * of one external setting. Gnetum does the same thing and is opted out of
 * explicitly in GnetumCompat; Lunar is a closed client with no such hook, so
 * there is nothing to opt out of.
 *
 * <p>This deliberately detects the symptom rather than the client. It compares
 * how often the HUD actually asks us to draw against the frame rate the game
 * reports, so it catches Lunar, a Gnetum whose internals moved, and whatever
 * does this next -- without naming or probing any of them.
 *
 * <p>The thresholds exist to avoid accusing an innocent machine. A player at 20
 * frames per second genuinely has a 20 Hz HUD, and that is correct, so a low
 * absolute rate proves nothing: only a HUD rate well beneath a healthy frame
 * rate does. One window of bad luck proves nothing either, so a verdict needs
 * several consecutive windows.
 */
public final class HudCacheDetector {
    /** How long one judgement window lasts. */
    static final long WINDOW_NANOS = 2_000_000_000L;

    /**
     * Frame rate beneath which no judgement is made. Below this the HUD and the
     * frame rate are close enough that caching is indistinguishable from a slow
     * machine, and a slow machine is not a bug to report.
     */
    static final int MINIMUM_FRAME_RATE = 45;

    /**
     * The share of the frame rate the HUD must fall under to count as throttled.
     * Caching clients run the HUD at roughly 20 Hz, so at 60 frames per second a
     * cached HUD lands near a third; a healthy HUD sits at essentially 1.0.
     */
    static final double THROTTLED_SHARE = 0.6D;

    /** Consecutive throttled windows required before saying anything. */
    static final int WINDOWS_BEFORE_REPORTING = 3;

    private long windowStartedAt;
    private int hudDrawsThisWindow;
    private long frameRateSumThisWindow;
    private int samplesThisWindow;
    private int consecutiveThrottledWindows;
    private boolean reported;
    private boolean started;

    /**
     * Records one HUD draw.
     *
     * @param frameRate the frame rate the game currently reports
     * @param nowNanos  a monotonic clock reading
     * @return true exactly once per run, on the draw that confirms the HUD is
     *     being throttled
     */
    public boolean observeHudDraw(int frameRate, long nowNanos) {
        if (reported) {
            return false;
        }
        if (!started) {
            started = true;
            windowStartedAt = nowNanos;
        }
        hudDrawsThisWindow++;
        if (frameRate > 0) {
            frameRateSumThisWindow += frameRate;
            samplesThisWindow++;
        }
        long elapsed = nowNanos - windowStartedAt;
        if (elapsed < WINDOW_NANOS) {
            return false;
        }
        boolean throttled = windowWasThrottled(elapsed);
        // A window that cannot be judged -- no frame rate, or one too low to
        // tell apart from caching -- resets the streak rather than counting
        // either way, so a verdict always rests on evidence.
        consecutiveThrottledWindows = throttled ? consecutiveThrottledWindows + 1 : 0;
        hudDrawsThisWindow = 0;
        frameRateSumThisWindow = 0;
        samplesThisWindow = 0;
        windowStartedAt = nowNanos;
        if (consecutiveThrottledWindows < WINDOWS_BEFORE_REPORTING) {
            return false;
        }
        reported = true;
        return true;
    }

    private boolean windowWasThrottled(long elapsedNanos) {
        if (samplesThisWindow == 0 || elapsedNanos <= 0) {
            return false;
        }
        double averageFrameRate = (double) frameRateSumThisWindow / samplesThisWindow;
        if (averageFrameRate < MINIMUM_FRAME_RATE) {
            return false;
        }
        double seconds = (double) elapsedNanos / 1_000_000_000D;
        double hudRate = hudDrawsThisWindow / seconds;
        return hudRate < averageFrameRate * THROTTLED_SHARE;
    }

    /** Whether the notice has already been given this run. */
    public boolean hasReported() {
        return reported;
    }
}
