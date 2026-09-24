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
