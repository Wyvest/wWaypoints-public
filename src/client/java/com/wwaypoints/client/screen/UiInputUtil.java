package com.wwaypoints.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

final class UiInputUtil {
	private UiInputUtil() {
	}

	static boolean isShiftDown() {
		Window window = Minecraft.getInstance().getWindow();
		return InputConstants.isKeyDown(window.getWindow(), 340) || InputConstants.isKeyDown(window.getWindow(), 344);
	}

	static boolean isCtrlDown() {
		Window window = Minecraft.getInstance().getWindow();
		return InputConstants.isKeyDown(window.getWindow(), 341) || InputConstants.isKeyDown(window.getWindow(), 345);
	}

	static boolean isAltDown() {
		Window window = Minecraft.getInstance().getWindow();
		return InputConstants.isKeyDown(window.getWindow(), 342) || InputConstants.isKeyDown(window.getWindow(), 346);
	}
}
