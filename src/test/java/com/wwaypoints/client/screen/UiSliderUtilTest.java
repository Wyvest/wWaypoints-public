package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class UiSliderUtilTest {
	@Test
	void clampPercentBoundsValuesToUiRange() {
		assertEquals(0, UiSliderUtil.clampPercent(-1));
		assertEquals(42, UiSliderUtil.clampPercent(42));
		assertEquals(100, UiSliderUtil.clampPercent(101));
	}

	@Test
	void inlineCaretMovementHonorsArrowAndBoundaryKeys() {
		assertEquals(0, UiSliderUtil.inlineEditMoveCaret("123", 2, GLFW.GLFW_KEY_HOME));
		assertEquals(3, UiSliderUtil.inlineEditMoveCaret("123", 2, GLFW.GLFW_KEY_END));
		assertEquals(1, UiSliderUtil.inlineEditMoveCaret("123", 2, GLFW.GLFW_KEY_LEFT));
		assertEquals(3, UiSliderUtil.inlineEditMoveCaret("123", 2, GLFW.GLFW_KEY_RIGHT));
		assertEquals(3, UiSliderUtil.inlineEditMoveCaret("123", 99, GLFW.GLFW_KEY_A));
	}

	@Test
	void inlineNumberKeysRespectAllowedCharacters() {
		assertEquals("5", UiSliderUtil.inlineNumberKeyText(GLFW.GLFW_KEY_5, false, false));
		assertEquals("7", UiSliderUtil.inlineNumberKeyText(GLFW.GLFW_KEY_KP_7, false, false));
		assertNull(UiSliderUtil.inlineNumberKeyText(GLFW.GLFW_KEY_PERIOD, false, false));
		assertEquals(".", UiSliderUtil.inlineNumberKeyText(GLFW.GLFW_KEY_PERIOD, true, false));
		assertNull(UiSliderUtil.inlineNumberKeyText(GLFW.GLFW_KEY_MINUS, true, false));
		assertEquals("-", UiSliderUtil.inlineNumberKeyText(GLFW.GLFW_KEY_MINUS, true, true));
	}
}
