package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModalScaleFitTest {
	@Test
	void partyFitsTheReported854By480WindowAtOneFramebufferPixelPerLogicalPixel() {
		float scale = ModalScaleFit.fit(1.5f, 2, 427, 240, 344, 384);
		assertEquals(0.5f, scale);
		assertTrue(344 * scale <= 427);
		assertTrue(384 * scale <= 240);
	}

	@Test
	void otherModalsAndAdequateWindowsRetainConfiguredScale() {
		assertEquals(1.5f, ModalScaleFit.fit(1.5f, 2, 427, 240, 0, 0));
		assertEquals(2f, ModalScaleFit.fit(2f, 1, 1920, 1080, 344, 384));
	}

	@Test
	void narrowAndVeryShortWindowsStillFitRatherThanClampingUpToOnePixel() {
		float scale = ModalScaleFit.fit(2f, 1, 200, 160, 344, 384);
		assertTrue(scale > 0);
		assertTrue(344 * scale <= 200);
		assertTrue(384 * scale <= 160);
	}
}
