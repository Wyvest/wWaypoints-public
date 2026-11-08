package com.wwaypoints.client.screen;

final class SettingsResetHold {
    static final long DURATION_MS = 3_000L;
    private boolean holding;
    private long startedMs;

    void start(long nowMs) { startedMs = nowMs; holding = true; }
    void cancel() { holding = false; }
    boolean isHolding() { return holding; }
    long remainingMs(long nowMs) {
        return holding ? Math.max(0L, DURATION_MS - Math.max(0L, nowMs - startedMs)) : DURATION_MS;
    }
    float progress(long nowMs) { return holding ? 1.0F - remainingMs(nowMs) / (float) DURATION_MS : 0.0F; }
    boolean complete(long nowMs) {
        if (!holding || remainingMs(nowMs) > 0L) return false;
        cancel();
        return true;
    }
}
