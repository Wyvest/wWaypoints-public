package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MyPresetRowLayoutTest {
    @Test void templateActionsStayClearOfThePreviewAtSmallMenuSizes() {
        for (int width : new int[]{328, 364, 493, 680}) {
            var row = MyPresetRowLayout.forTemplates(20, width);
            assertTrue(row.previewSize() >= 80);
            assertTrue(row.nameRight() + 12 <= row.shareX());
            assertEquals(width < 560 ? 24 : 132, row.editW());
            assertTrue(row.nameRight() - row.nameX() >= 90);
            assertTrue(row.previewX() + row.previewSize() + 8 <= row.shareX());
            assertTrue(row.shareX() + row.shareW() < row.editX());
            assertTrue(row.editX() + row.editW() < row.deleteX());
            assertEquals(row.rowX() + row.rowW() - 12, row.deleteX() + row.deleteW());
        }
    }

    @Test void libraryRowsUseLargerPreviewsAndKeepNamesClearOfControls() {
        for (int width : new int[]{328, 400, 480, 493, 520, 680}) {
            var row = MyPresetRowLayout.forLibrary(20, width);
            assertEquals(width < 480, row.twoLine());
            assertEquals(width < 480 ? 56 : 60, row.previewSize());
            assertTrue(row.nameRight() - row.nameX() >= 128, "Preset names need usable width at " + width);
            assertTrue(row.previewX() + row.previewSize() + 8 <= row.keybindX());
            assertTrue(row.keybindX() + row.keybindW() < row.visibilityX());
            assertTrue(row.visibilityX() + row.visibilityW() < row.copyX());
            assertTrue(row.copyX() + row.copyW() < row.shareX());
            assertTrue(row.shareX() + row.shareW() < row.editX());
            assertTrue(row.editX() + row.editW() < row.deleteX());
            assertTrue(row.deleteX() + row.deleteW() <= row.rowX() + row.rowW() - 12);
            int nameTop = row.nameYOffset(74, 9);
            int actionsTop = row.actionYOffset(74);
            assertTrue(nameTop >= row.nameHitTop());
            assertTrue(nameTop + 9 <= row.nameHitBottom(74));
            if (row.twoLine()) {
                assertTrue(nameTop + 9 < actionsTop);
            } else {
                assertEquals(70, actionsTop * 2 + row.actionHeight());
                assertTrue(row.nameRight() + 12 <= row.keybindX());
                assertEquals(70, nameTop * 2 + 9, 1);
            }
        }
    }
}
