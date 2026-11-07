package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class UiSliderLayoutTest {
    @Test
    void valuesAndInlineEditorsStayAboveTheThumbAndDefaultMarker() {
        for (int height : new int[]{20, 22, 24, 28, 32}) {
            for (int y : new int[]{0, 37, 200}) {
                int trackY = UiSliderLayout.trackY(y, height);
                int thumbTop = trackY - 2;
                int thumbBottom = thumbTop + 7;
                int markerTop = trackY - 1;
                int markerBottom = trackY + 4;
                int boxBottom = y + UiSliderLayout.valueBoxHeight(height);
                // Include vanilla text shadow and the inline editor's end caret.
                int textBottom = UiSliderLayout.textY(y, height, 9) + 10;
                assertTrue(textBottom <= boxBottom);
                assertTrue(boxBottom < thumbTop, "Value box touches thumb at height " + height);
                assertTrue(boxBottom < markerTop);
                assertTrue(thumbBottom <= y + height);
                assertTrue(markerBottom < y + height);
            }
        }
    }
}
