package com.wwaypoints.client.screen;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class IconGridLayoutTest {
    @Test
    void keyboardFocusSkipsTheSeparatorAndPreservesTheColumn() {
        var cells = Arrays.asList("pin-one", "pin-two", null, null, "item-one", "item-two", "item-three");

        assertEquals(0, IconGridLayout.moveFocus(cells, -1, 2));
        assertEquals(4, IconGridLayout.moveFocus(cells, 0, 2));
        assertEquals(5, IconGridLayout.moveFocus(cells, 1, 2));
        assertEquals(5, IconGridLayout.moveFocus(cells, 5, 2));
        assertEquals(1, IconGridLayout.moveFocus(cells, 5, -2));
    }

    @Test
    void keyboardFocusKeepsTheSelectedRowWithinTheViewport() {
        assertEquals(2, IconGridLayout.revealRow(4, 0, 3, 8));
        assertEquals(1, IconGridLayout.revealRow(1, 2, 3, 8));
        assertEquals(2, IconGridLayout.revealRow(3, 2, 3, 8));
    }
}

