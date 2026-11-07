package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsSearchHighlightTest {
	@Test
	void trackAndMovingTrailCoverOnlyTheBorderWithoutCornerOverdraw() {
		for (int[] size : new int[][] {{2, 2}, {3, 8}, {640, 38}}) {
			int w = size[0], h = size[1];
			for (int corners = 0; corners < 4; corners++) {
				boolean roundTop = (corners & 1) != 0, roundBottom = (corners & 2) != 0;
			for (int elapsed = 0; elapsed < 1000; elapsed += 7) {
				int[][] hits = new int[h][w];
				SettingsSearchHighlight.render(10, 20, w, h, roundTop, roundBottom, 1000 - elapsed, true, (x0, y0, x1, y1, color) -> {
					assertTrue(x1 > x0 && y1 > y0);
					for (int y = y0 - 20; y < y1 - 20; y++) {
						for (int x = x0 - 10; x < x1 - 10; x++) {
							assertTrue(x == 0 || x == w - 1 || y == 0 || y == h - 1);
							assertTrue(++hits[y][x] <= 2, "Track plus at most one trail segment");
						}
					}
				});
				for (int y = 0; y < h; y++) {
					for (int x = 0; x < w; x++) {
						boolean cutCorner = (x == 0 || x == w - 1) && (y == 0 && roundTop || y == h - 1 && roundBottom);
						assertEquals(!cutCorner && (x == 0 || x == w - 1 || y == 0 || y == h - 1), hits[y][x] > 0);
					}
				}
			}
			}
		}
	}

	@Test
	void boundsFollowCardSidesDividersAndOuterCornersRatherThanTextPadding() {
		var cards = java.util.List.of(new ContentCard(100, 260, "Notifications"), new ContentCard(280, 340, "Other"));
		var rows = java.util.List.of(row(124, "First"), row(160, "Middle"), row(210, "Last"), row(304, "First"));
		assertEquals(new SettingsSearchHighlight.Bounds(208, 120, 684, 37, true, false),
			SettingsShellRenderer.rowHighlightBounds(cards, rows, 200, 900, "Notifications", "First"));
		assertEquals(new SettingsSearchHighlight.Bounds(208, 156, 684, 51, false, false),
			SettingsShellRenderer.rowHighlightBounds(cards, rows, 200, 900, "Notifications", "Middle"));
		assertEquals(new SettingsSearchHighlight.Bounds(208, 206, 684, 54, false, true),
			SettingsShellRenderer.rowHighlightBounds(cards, rows, 200, 900, "Notifications", "Last"));
		assertEquals(new SettingsSearchHighlight.Bounds(208, 300, 684, 40, true, true),
			SettingsShellRenderer.rowHighlightBounds(cards, rows, 200, 900, "Other", "First"));
		assertNull(SettingsShellRenderer.rowHighlightBounds(cards, rows, 200, 900, "Other", "Middle"));
	}

	private static RowText row(int y, String label) {
		return new RowText(y, label, "Description", null, 26, 224, 320, 0, 0, null);
	}

	@Test
	void disabledAnimationsKeepAStaticTrackAndExpiryDrawsNothing() {
		int[] calls = {0};
		SettingsSearchHighlight.render(0, 0, 100, 20, 500, false, (a, b, c, d, color) -> {
			assertEquals(58, color >>> 24);
			calls[0]++;
		});
		assertEquals(4, calls[0]);
		SettingsSearchHighlight.render(0, 0, 100, 20, 0, true, (a, b, c, d, color) -> fail("Expired"));
		SettingsSearchHighlight.render(0, 0, 0, 20, 500, true, (a, b, c, d, color) -> fail("Empty"));
	}
}
