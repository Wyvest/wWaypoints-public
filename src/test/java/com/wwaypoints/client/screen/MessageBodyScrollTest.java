package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MessageBodyScrollTest {
	@Test
	void textThatFitsDoesNotScroll() {
		MessageBodyScroll scroll = new MessageBodyScroll();
		scroll.measure(5, 8);
		assertFalse(scroll.scrollable());
		assertFalse(scroll.scrollBy(-1), "a message that fits must ignore the wheel");
		assertEquals(0, scroll.offset());
	}

	@Test
	void scrollingStopsAtBothEnds() {
		MessageBodyScroll scroll = new MessageBodyScroll();
		scroll.measure(20, 8);
		assertEquals(12, scroll.overflow());
		for (int i = 0; i < 50; i++) scroll.scrollBy(-1);
		assertEquals(12, scroll.offset(), "must not scroll past the last line");
		for (int i = 0; i < 50; i++) scroll.scrollBy(1);
		assertEquals(0, scroll.offset(), "must not scroll above the first line");
	}

	/**
	 * A resize can leave the offset beyond the new end. Re-measuring has to pull
	 * it back, or the body renders blank until the player scrolls up.
	 */
	@Test
	void resizingReclampsAnOffsetThatIsNowTooFar() {
		MessageBodyScroll scroll = new MessageBodyScroll();
		scroll.measure(30, 5);
		for (int i = 0; i < 40; i++) scroll.scrollBy(-1);
		assertEquals(25, scroll.offset());
		scroll.measure(30, 28);
		assertEquals(2, scroll.offset());
		scroll.measure(30, 30);
		assertEquals(0, scroll.offset());
	}

	@Test
	void progressSpansTheWholeRange() {
		MessageBodyScroll scroll = new MessageBodyScroll();
		scroll.measure(20, 10);
		assertEquals(0f, scroll.progress());
		for (int i = 0; i < 20; i++) scroll.scrollBy(-1);
		assertEquals(1f, scroll.progress());
	}

	/** Dragging the thumb maps pixels back to whole lines, both ends clamped. */
	@Test
	void draggingMapsPixelsToLines() {
		MessageBodyScroll scroll = new MessageBodyScroll();
		scroll.measure(20, 8);
		scroll.offsetFromPixels(0, 10);
		assertEquals(0, scroll.offset());
		scroll.offsetFromPixels(50, 10);
		assertEquals(5, scroll.offset());
		// Past the end clamps rather than scrolling into blank space.
		scroll.offsetFromPixels(10_000, 10);
		assertEquals(scroll.overflow(), scroll.offset());
		scroll.offsetFromPixels(-500, 10);
		assertEquals(0, scroll.offset());
	}

	@Test
	void pixelGeometryMatchesTheLineCounts() {
		MessageBodyScroll scroll = new MessageBodyScroll();
		scroll.measure(20, 8);
		assertEquals(200, scroll.contentPixels(10));
		assertEquals(80, scroll.viewportPixels(10));
		scroll.offsetFromPixels(30, 10);
		assertEquals(30, scroll.offsetPixels(10));
	}

	/** A zero line height would divide by zero; it must simply do nothing. */
	@Test
	void zeroLineHeightIsSafe() {
		MessageBodyScroll scroll = new MessageBodyScroll();
		scroll.measure(20, 8);
		scroll.offsetFromPixels(100, 0);
		assertEquals(0, scroll.offset());
	}

	/** A zero-height panel must not divide by zero or render a negative range. */
	@Test
	void degenerateMeasurementsAreSafe() {
		MessageBodyScroll scroll = new MessageBodyScroll();
		scroll.measure(0, 0);
		assertEquals(0, scroll.offset());
		assertEquals(0, scroll.overflow());
		assertFalse(scroll.scrollable());
		assertEquals(0f, scroll.progress());
	}
}
