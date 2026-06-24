package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiListViewportTest {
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
}
