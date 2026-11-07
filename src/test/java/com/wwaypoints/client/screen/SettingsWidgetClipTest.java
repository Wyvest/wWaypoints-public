package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsWidgetClipTest {
	@Test void partiallyScrolledRowOnlyAllowsHoverInsideTheVisibleViewport() {
		var clip = new SettingsScreenChromeRenderer.WidgetClip(100, 60, 400, 300);
		assertTrue(clip.intersects(45, 20));
		assertFalse(clip.contains(200, 50), "Hidden button area must not trigger an outline or tooltip");
		assertTrue(clip.contains(200, 62));
		assertFalse(clip.intersects(40, 20));
		assertFalse(clip.intersects(300, 20));
		assertTrue(clip.intersects(295, 20));
		assertFalse(clip.contains(200, 305));
	}

	@Test void viewportEdgesUseTheSameExclusiveBottomAndRightAsTheScissor() {
		var clip = new SettingsScreenChromeRenderer.WidgetClip(100, 60, 400, 300);
		assertTrue(clip.contains(100, 60));
		assertTrue(clip.contains(399, 299));
		assertFalse(clip.contains(400, 100));
		assertFalse(clip.contains(200, 300));
		assertFalse(clip.contains(99, 100));
	}
}
