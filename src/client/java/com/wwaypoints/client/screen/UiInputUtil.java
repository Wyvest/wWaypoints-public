package com.wwaypoints.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

final class UiInputUtil {
	private UiInputUtil() {
	}

	static boolean isShiftDown() {
		//? if >=26.3 {
		/*return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
		*///?} else {
		Window window = Minecraft.getInstance().getWindow();
		return InputConstants.isKeyDown(window, 340) || InputConstants.isKeyDown(window, 344);
		//?}
	}

	static boolean isCtrlDown() {
		//? if >=26.3 {
		/*return InputConstants.isKeyDown(InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
		*///?} else {
		Window window = Minecraft.getInstance().getWindow();
		return InputConstants.isKeyDown(window, 341) || InputConstants.isKeyDown(window, 345);
		//?}
	}

	static boolean isAltDown() {
		//? if >=26.3 {
		/*return InputConstants.isKeyDown(InputConstants.KEY_LALT) || InputConstants.isKeyDown(InputConstants.KEY_RALT);
		*///?} else {
		Window window = Minecraft.getInstance().getWindow();
		return InputConstants.isKeyDown(window, 342) || InputConstants.isKeyDown(window, 346);
		//?}
	}
}
