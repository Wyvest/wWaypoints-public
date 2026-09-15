//? if >=26.3 {
/*package com.wwaypoints.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

// Keeps screen mouse indices stable at the SDL event boundary.
public final class SdlInputCompat {
	private SdlInputCompat() {}

	public static int legacyMouseButton(MouseButtonEvent nativeEvent) {
		return legacyMouseButtonValue(nativeEvent.buttonInfo().button());
	}

	public static int legacyMouseButtonValue(int nativeButton) {
		return switch (nativeButton) {
			case 1 -> 0;
			case 2 -> 2;
			case 3 -> 1;
			default -> nativeButton > 3 ? nativeButton - 1 : -1;
		};
	}

	public static int nativeMouseButtonValue(int legacyButton) {
		return switch (legacyButton) {
			case 0 -> 1;
			case 1 -> 3;
			case 2 -> 2;
			default -> legacyButton >= 3 ? legacyButton + 1 : 0;
		};
	}

	public static InputConstants.Key mouseKey(int legacyButton) {
		var mouseType = InputConstants.Type.MOUSE;
		return mouseType.getOrCreate(nativeMouseButtonValue(legacyButton));
	}

	public static MouseButtonEvent mouseEvent(double x, double y, int legacyButton) {
		return new MouseButtonEvent(x, y, new MouseButtonInfo(nativeMouseButtonValue(legacyButton), 0));
	}
}
*///?}
