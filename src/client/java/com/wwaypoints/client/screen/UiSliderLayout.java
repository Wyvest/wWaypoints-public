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
        int boxHeight = valueBoxHeight(height);
        // Leave room for the shadow and edit caret in the tightest slider rows.
        int latestTextY = y + Math.max(0, boxHeight - lineHeight - 1);
        return Math.min(latestTextY, UiRenderUtil.centeredTextY(y, boxHeight, lineHeight));
    }
}
