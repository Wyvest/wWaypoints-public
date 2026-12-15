//? if >=26.3 {
/*package com.wwaypoints.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

final class SdlInputCompatibilityTest {
	@Test
	void everyMouseButtonRoundTripsThroughTheScreenBoundary() {
		for (int button = 0; button < 8; button++) {
			int nativeButton = SdlInputCompat.nativeMouseButtonValue(button);
			var event = new MouseButtonEvent(17, 29, new MouseButtonInfo(nativeButton, 0));
			assertEquals(button, SdlInputCompat.legacyMouseButton(event));
			assertEquals(nativeButton, SdlInputCompat.mouseKey(button).getValue());
		}
		assertSame(InputConstants.getKey("key.mouse.left"), SdlInputCompat.mouseKey(0));
		assertSame(InputConstants.getKey("key.mouse.right"), SdlInputCompat.mouseKey(1));
		assertSame(InputConstants.getKey("key.mouse.middle"), SdlInputCompat.mouseKey(2));
	}

	@Test
	void bothDigitRowsKeepZeroAndOneThroughNine() {
		int[] row = {InputConstants.KEY_0, InputConstants.KEY_1, InputConstants.KEY_2,
			InputConstants.KEY_3, InputConstants.KEY_4, InputConstants.KEY_5,
			InputConstants.KEY_6, InputConstants.KEY_7, InputConstants.KEY_8, InputConstants.KEY_9};
		int[] pad = {InputConstants.KEY_NUMPAD0, InputConstants.KEY_NUMPAD1, InputConstants.KEY_NUMPAD2,
			InputConstants.KEY_NUMPAD3, InputConstants.KEY_NUMPAD4, InputConstants.KEY_NUMPAD5,
			InputConstants.KEY_NUMPAD6, InputConstants.KEY_NUMPAD7, InputConstants.KEY_NUMPAD8, InputConstants.KEY_NUMPAD9};
		for (int digit = 0; digit < 10; digit++) {
			assertEquals(Integer.toString(digit), NumericKeyInput.text(row[digit]));
			assertEquals(Integer.toString(digit), NumericKeyInput.text(pad[digit]));
		}
	}

	@Test
	void defaultKeysAndSavedFolderNamesRetainTheirMeaning() {
		assertEquals(InputConstants.getKey("key.keyboard.f").getValue(), GLFW26.GLFW_KEY_F);
		assertEquals(InputConstants.getKey("key.keyboard.m").getValue(), GLFW26.GLFW_KEY_M);
		assertEquals(InputConstants.getKey("key.keyboard.n").getValue(), GLFW26.GLFW_KEY_N);
		assertEquals(InputConstants.getKey("key.keyboard.k").getValue(), GLFW26.GLFW_KEY_K);
		assertEquals(InputConstants.getKey("key.keyboard.minus").getValue(), GLFW26.GLFW_KEY_MINUS);
		assertSame(InputConstants.UNKNOWN, InputConstants.getKey("key.keyboard.unknown"));
	}
}
*///?}
