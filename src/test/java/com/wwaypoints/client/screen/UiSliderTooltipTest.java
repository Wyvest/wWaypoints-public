package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class UiSliderTooltipTest {
	@Test
	void rangeSliderHintDescribesItsNumberBoxesAndOtherSlidersKeepTheRightClickHint() {
		var range = new UiRangeSlider(0, 0, 200, 20, 0, 10, 1, 1, () -> 8f, () -> 2f, (start, end) -> { }, Component::empty);
		var slider = new RangedFloatSlider(0, 0, 200, 20, () -> 5f, value -> { }, 0, 10, 1, value -> Component.empty(), 5);

		assertEquals("Click a number to set its value.", UiSliderTooltip.hintFor(range).getString());
		assertEquals("Right click to set value.", UiSliderTooltip.hintFor(slider).getString());
	}
}
