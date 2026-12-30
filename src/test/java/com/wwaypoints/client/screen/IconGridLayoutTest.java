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

    /** Four columns of 25 pixels from (10, 20), 60 pixels high: two full rows and 10 pixels of a third. */
    private static int at(double x, double y, int scrollRow) {
        return IconGridLayout.indexAt(x, y, 10, 20, 25, 4, 60, scrollRow);
    }

    @Test
    void theVisiblePartOfAPartlyShownRowCanBePointedAt() {
        assertEquals(8, at(11, 71, 0));
        assertEquals(11, at(109, 79, 0));
        assertEquals(20, at(11, 75, 3));
    }

    @Test
    void nothingBelowOrBesideTheVisibleGridCanBePointedAt() {
        assertEquals(-1, at(11, 80, 0));
        assertEquals(-1, at(11, 95, 0));
        assertEquals(-1, at(110, 30, 0));
        assertEquals(-1, IconGridLayout.indexAt(11, 70, 10, 20, 25, 4, 50, 0), "Only full rows: the edge is outside");
    }

    @Test
    void fullRowsStayTheSame() {
        assertEquals(0, at(10, 20, 0));
        assertEquals(3, at(109, 44, 0));
        assertEquals(4, at(10, 45, 0));
        assertEquals(17, at(36, 69, 3));
    }

    @Test
    void keyboardFocusKeepsTheSelectedRowWithinTheViewport() {
        assertEquals(2, IconGridLayout.revealRow(4, 0, 3, 8));
        assertEquals(1, IconGridLayout.revealRow(1, 2, 3, 8));
        assertEquals(2, IconGridLayout.revealRow(3, 2, 3, 8));
    }
}

