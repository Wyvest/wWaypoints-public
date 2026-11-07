package com.wwaypoints.client.screen;

/** Keeps value text/editing above the rail, including in compact 20-pixel rows. */
final class UiSliderLayout {
    private UiSliderLayout() {}

    static int trackY(int y, int height) {
        return y + height - 5;
    }

    static int valueBoxHeight(int height) {
        return Math.max(12, Math.min(16, height - 8));
    }

    static int textY(int y, int height, int lineHeight) {
        return y + Math.max(0, (valueBoxHeight(height) - lineHeight) / 2);
    }
}
