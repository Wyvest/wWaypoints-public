package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiListViewportTest {
	@Test
	void rowIndexExcludesMenuPaddingAndTheBottomEdge() {
		assertEquals(-1, UiListViewport.rowIndexAt(23.9, 24, 18, 2));
		assertEquals(0, UiListViewport.rowIndexAt(24, 24, 18, 2));
		assertEquals(1, UiListViewport.rowIndexAt(42, 24, 18, 2));
		assertEquals(1, UiListViewport.rowIndexAt(59.9, 24, 18, 2));
		assertEquals(-1, UiListViewport.rowIndexAt(60, 24, 18, 2));
		assertEquals(-1, UiListViewport.rowIndexAt(24, 24, 18, 0));
	}

	@Test
	void containsUsesInclusiveListBounds() {
		assertTrue(UiListViewport.contains(10.0, 20.0, 10, 20, 100, 50));
		assertTrue(UiListViewport.contains(110.0, 70.0, 10, 20, 100, 50));
		assertFalse(UiListViewport.contains(110.1, 70.0, 10, 20, 100, 50));
		assertFalse(UiListViewport.contains(110.0, 70.1, 10, 20, 100, 50));
	}

	@Test
	void containsWithExtraTopExtendsOnlyUpward() {
		assertTrue(UiListViewport.containsWithExtraTop(10.0, 15.0, 10, 20, 100, 50, 5));
		assertFalse(UiListViewport.containsWithExtraTop(10.0, 14.9, 10, 20, 100, 50, 5));
		assertTrue(UiListViewport.containsWithExtraTop(110.0, 70.0, 10, 20, 100, 50, 5));
		assertFalse(UiListViewport.containsWithExtraTop(110.0, 70.1, 10, 20, 100, 50, 5));
	}

	@Test
	void clampScrollPreservesExistingMinAndPaddingMax() {
		assertEquals(0.0, UiListViewport.clampScroll(-1.0, 200, 100, 20));
		assertEquals(50.0, UiListViewport.clampScroll(50.0, 200, 100, 20));
		assertEquals(120.0, UiListViewport.clampScroll(500.0, 200, 100, 20));
		assertEquals(0.0, UiListViewport.clampScroll(50.0, 80, 100, 20));
	}

	@Test
	void detailsScrollIgnoresTinyOverflow() {
		assertFalse(WaypointListViewportModel.detailsCanScroll(106, 20, 120));
		assertEquals(0.0, WaypointListViewportModel.clampDetailsScroll(4.0, 106, 20, 120));
		assertTrue(WaypointListViewportModel.detailsCanScroll(107, 20, 120));
		assertEquals(7.0, WaypointListViewportModel.clampDetailsScroll(20.0, 107, 20, 120));
	}

	@Test
	void pixelScrollHelpersPreserveExistingClampAndWheelRules() {
		assertEquals(0.0, UiListViewport.clampPixelScroll(-1.0, 100.0));
		assertEquals(40.5, UiListViewport.clampPixelScroll(40.5, 100.0));
		assertEquals(100.0, UiListViewport.clampPixelScroll(140.5, 100.0));
		assertEquals(0.0, UiListViewport.clampPixelScroll(40.5, -1.0));
		assertEquals(28.0, UiListViewport.scrollPixelsByWheel(40.0, 1.0, 12.0, 100.0));
		assertEquals(52.0, UiListViewport.scrollPixelsByWheel(40.0, -1.0, 12.0, 100.0));
		assertEquals(40.0, UiListViewport.scrollPixelsByWheel(40.0, 0.0, 12.0, 100.0));
		assertEquals(0, UiListViewport.clampPixelScroll(-1, 100));
		assertEquals(40, UiListViewport.clampPixelScroll(40, 100));
		assertEquals(100, UiListViewport.clampPixelScroll(140, 100));
		assertEquals(22, UiListViewport.scrollPixelsByWheel(40, 1.0, 18, 100));
		assertEquals(58, UiListViewport.scrollPixelsByWheel(40, -1.0, 18, 100));
	}

	@Test
	void rowScrollHelpersPreserveExistingClampAndWheelRules() {
		assertEquals(0, UiListViewport.maxScrollRow(4, 5));
		assertEquals(8, UiListViewport.maxScrollRow(13, 5));
		assertEquals(0, UiListViewport.clampScrollRow(-2, 13, 5));
		assertEquals(4, UiListViewport.clampScrollRow(4, 13, 5));
		assertEquals(8, UiListViewport.clampScrollRow(99, 13, 5));
		assertEquals(3, UiListViewport.scrollRowByWheel(4, 1.0, 13, 5));
		assertEquals(5, UiListViewport.scrollRowByWheel(4, -1.0, 13, 5));
		assertEquals(4, UiListViewport.scrollRowByWheel(4, 0.0, 13, 5));
		assertEquals(0, UiListViewport.scrollRowByWheel(0, 1.0, 13, 5));
		assertEquals(8, UiListViewport.scrollRowByWheel(8, -1.0, 13, 5));
	}

	@Test
	void rowTopForIndexMatchesWaypointListFallbackMath() {
		assertEquals(100, UiListViewport.rowTopForIndex(100, 0.0, 26, 0));
		assertEquals(126, UiListViewport.rowTopForIndex(100, 0.0, 26, 1));
		assertEquals(114, UiListViewport.rowTopForIndex(100, 12.5, 26, 1));
	}

	@Test
	void containsWithNonNegativeWidthClampsOnlyWidth() {
		assertTrue(UiListViewport.containsWithNonNegativeWidth(10.0, 20.0, 10, 20, -5, 40));
		assertFalse(UiListViewport.containsWithNonNegativeWidth(10.1, 20.0, 10, 20, -5, 40));
		assertTrue(UiListViewport.containsWithNonNegativeWidth(110.0, 40.0, 10, 20, 100, 40));
		assertFalse(UiListViewport.containsWithNonNegativeWidth(110.0, 40.1, 10, 20, 100, 40));
	}

	@Test
	void fullyContainsRectRequiresAllEdgesInsideViewport() {
		assertTrue(UiListViewport.fullyContainsRect(10, 20, 16, 16, 10, 20, 100, 50));
		assertTrue(UiListViewport.fullyContainsRect(94, 54, 16, 16, 10, 20, 100, 50));
		assertFalse(UiListViewport.fullyContainsRect(9, 20, 16, 16, 10, 20, 100, 50));
		assertFalse(UiListViewport.fullyContainsRect(10, 19, 16, 16, 10, 20, 100, 50));
		assertFalse(UiListViewport.fullyContainsRect(95, 54, 16, 16, 10, 20, 100, 50));
		assertFalse(UiListViewport.fullyContainsRect(94, 55, 16, 16, 10, 20, 100, 50));
	}

	@Test
	void scrollbarThumbReturnsNullWhenViewportCannotScroll() {
		assertNull(UiListViewport.scrollbarThumb(10, 100, 0, 200, 0.0, 18));
		assertNull(UiListViewport.scrollbarThumb(10, 100, 100, 100, 0.0, 18));
		assertNull(UiListViewport.scrollbarThumb(10, 100, 120, 100, 0.0, 18));
	}

	@Test
	void scrollbarThumbMatchesExistingProportionalMath() {
		UiListViewport.ScrollbarThumb top = UiListViewport.scrollbarThumb(10, 100, 100, 250, 0.0, 18);
		UiListViewport.ScrollbarThumb middle = UiListViewport.scrollbarThumb(10, 100, 100, 250, 75.0, 18);
		UiListViewport.ScrollbarThumb bottom = UiListViewport.scrollbarThumb(10, 100, 100, 250, 150.0, 18);

		assertEquals(10, top.y());
		assertEquals(40, top.height());
		assertEquals(40, middle.y());
		assertEquals(40, middle.height());
		assertEquals(70, bottom.y());
		assertEquals(40, bottom.height());
	}

	@Test
	void scrollbarThumbAppliesMinimumThumbHeight() {
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(10, 100, 20, 1000, 490.0, 22);

		assertEquals(49, thumb.y());
		assertEquals(22, thumb.height());
	}

	@Test
	void scrollbarThumbMatchesExistingRowScrollbarMath() {
		UiListViewport.ScrollbarThumb first = UiListViewport.scrollbarThumb(20, 80, 5, 13, 0.0, 18);
		UiListViewport.ScrollbarThumb middle = UiListViewport.scrollbarThumb(20, 80, 5, 13, 4.0, 18);
		UiListViewport.ScrollbarThumb last = UiListViewport.scrollbarThumb(20, 80, 5, 13, 8.0, 18);

		assertEquals(20, first.y());
		assertEquals(31, first.height());
		assertEquals(45, middle.y());
		assertEquals(31, middle.height());
		assertEquals(69, last.y());
		assertEquals(31, last.height());
	}

	@Test
	void scrollForScrollbarThumbMatchesExistingDragMath() {
		assertEquals(0.0, UiListViewport.scrollForScrollbarThumb(5.0, 10, 100, 40, 150.0));
		assertEquals(75.0, UiListViewport.scrollForScrollbarThumb(40.0, 10, 100, 40, 150.0));
		assertEquals(150.0, UiListViewport.scrollForScrollbarThumb(90.0, 10, 100, 40, 150.0));
		assertEquals(150.0, UiListViewport.scrollForScrollbarThumb(120.0, 10, 100, 40, 150.0));
		assertEquals(0.0, UiListViewport.scrollForScrollbarThumb(40.0, 10, 100, 40, -1.0));
	}

	@Test
	void scrollbarClickHelpersUseTrackHitPaddingAndThumbMath() {
		assertTrue(UiListViewport.scrollbarTrackContains(97.0, 50.0, 100, 20, 80, 4));
		assertTrue(UiListViewport.scrollbarTrackContains(106.0, 100.0, 100, 20, 80, 4));
		assertFalse(UiListViewport.scrollbarTrackContains(95.0, 50.0, 100, 20, 80, 4));
		assertFalse(UiListViewport.scrollbarTrackContains(100.0, 101.0, 100, 20, 80, 4));
		assertEquals(150.0, UiListViewport.scrollbarMaxScroll(100, 250));
		assertEquals(75.0, UiListViewport.scrollForScrollbarClick(60.0, 20.0, 10, 100, 100, 250, 18));
		assertEquals(4, UiListViewport.scrollRowForScrollbarClick(60.0, 15.0, 20, 80, 5, 13, 18));
	}
}
