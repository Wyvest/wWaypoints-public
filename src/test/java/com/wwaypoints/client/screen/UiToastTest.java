package com.wwaypoints.client.screen;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiToastTest {
	@AfterEach void clear() { UiToast.clear(); }

	@Test void theNewestNoticeReplacesTheOldOne() {
		UiToast.post("first", UiToast.Level.WARN, 1_000L);
		UiToast.post("second", UiToast.Level.GOOD, 1_100L);
		UiToast toast = UiToast.current(1_200L);
		assertNotNull(toast);
		// These describe one connection, so only the newest is still true.
		assertEquals("second", toast.text());
		assertEquals(UiToast.Level.GOOD, toast.level());
	}

	@Test void aNoticeExpiresOnItsOwn() {
		UiToast.post("done", UiToast.Level.GOOD, 0L);
		assertNotNull(UiToast.current(UiToast.GOOD_LIFETIME_MS - 1));
		assertNull(UiToast.current(UiToast.GOOD_LIFETIME_MS));
		// Expiry must not resurrect on a later read.
		assertNull(UiToast.current(UiToast.GOOD_LIFETIME_MS + 5_000));
	}

	@Test void aFailureOutlivesASuccess() {
		assertTrue(UiToast.BAD_LIFETIME_MS > UiToast.WARN_LIFETIME_MS);
		assertTrue(UiToast.WARN_LIFETIME_MS > UiToast.GOOD_LIFETIME_MS);
	}

	@Test void blankTextIsNotPosted() {
		UiToast.post("  ", UiToast.Level.BAD, 0L);
		UiToast.post(null, UiToast.Level.BAD, 0L);
		assertNull(UiToast.current(1L));
	}

	@Test void fadeIsOpaqueThroughTheMiddleAndInvisibleAtTheEnds() {
		assertEquals(0, UiToastRenderer.alphaFor(0f));
		assertEquals(255, UiToastRenderer.alphaFor(0.5f));
		assertEquals(0, UiToastRenderer.alphaFor(1f));
		for (float p = 0f; p <= 1f; p += 0.05f) {
			int alpha = UiToastRenderer.alphaFor(p);
			assertTrue(alpha >= 0 && alpha <= 255, "alpha out of range at " + p + ": " + alpha);
		}
	}

	@Test void fadeScalesAColoursOwnAlphaRatherThanReplacingIt() {
		// POPUP_PANEL_BG is 0xF0-opaque; at half fade it must not become opaque.
		int faded = UiToastRenderer.withAlpha(0xF0101010, 128);
		assertEquals(0x10, faded & 0xFF, "the colour channels must survive");
		int alpha = (faded >>> 24) & 0xFF;
		assertTrue(alpha < 0xF0, "fade must reduce the original alpha, got " + alpha);
		assertEquals(0xF0, (UiToastRenderer.withAlpha(0xF0101010, 255) >>> 24) & 0xFF);
	}
}
