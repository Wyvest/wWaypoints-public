package com.wwaypoints.client.screen;

import com.wwaypoints.client.TestMouseEvents;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiRangeSliderDragTest {
	private final float[] saved = {8f, 2f};
	private final UiRangeSlider slider = new UiRangeSlider(0, 0, 216, 20, 0, 10, 0.1f, 1,
		() -> saved[0], () -> saved[1], (start, end) -> {
			saved[0] = start;
			saved[1] = end;
		}, Component::empty);

	/** The track runs from larger values on the left (x 8) to 0 on the right (x 208), below the value boxes. */
	private static MouseButtonEvent at(double x, double y) {
		return TestMouseEvents.leftClick(x, y);
	}

	@Test
	void aStillPointerKeepsItsValueWhenTheStartIsAboveTheUsualMaximum() {
		saved[0] = 40f;
		slider.mouseClicked(at(58, 18), false);
		assertEquals(30f, saved[0], 0.001f);
		for (int y = 19; y < 30; y++) {
			assertTrue(slider.mouseDragged(at(58, y), 0, 1));
			assertEquals(30f, saved[0], 0.001f);
			assertEquals(58, slider.nativeHandleX(true), "The handle stays under the pointer");
		}
	}

	@Test
	void theNextDragUsesTheNewRange() {
		saved[0] = 40f;
		slider.mouseClicked(at(98, 18), false);
		assertEquals(22f, saved[0], 0.001f);
		slider.mouseReleased(at(98, 18));
		assertEquals(8, slider.nativeHandleX(true));
		slider.mouseClicked(at(18, 18), false);
		assertEquals(20.9f, saved[0], 0.001f);
	}

	@Test
	void ordinaryDragsStillFollowThePointerAndKeepTheOrder() {
		slider.mouseClicked(at(48, 18), false);
		assertEquals(8f, saved[0], 0.001f);
		slider.mouseDragged(at(28, 18), -20, 0);
		assertEquals(9f, saved[0], 0.001f);
		slider.mouseDragged(at(208, 18), 180, 0);
		assertEquals(2f, saved[0], 0.001f);
		assertEquals(2f, saved[1], 0.001f);
	}
}
