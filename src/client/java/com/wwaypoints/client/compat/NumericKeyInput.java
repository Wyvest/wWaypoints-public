package com.wwaypoints.client.compat;

import org.lwjgl.glfw.GLFW;

/** Converts both keyboard digit rows without relying on their native ordering. */
public final class NumericKeyInput {
	private NumericKeyInput() {}

	public static String text(int key) {
		//? if >=26.3 {
		/*if (key == com.mojang.blaze3d.platform.InputConstants.KEY_0
			|| key == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD0) return "0";
		if (key >= com.mojang.blaze3d.platform.InputConstants.KEY_1
			&& key <= com.mojang.blaze3d.platform.InputConstants.KEY_9) {
			return Integer.toString(key - com.mojang.blaze3d.platform.InputConstants.KEY_1 + 1);
		}
		if (key >= com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD1
			&& key <= com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD9) {
			return Integer.toString(key - com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD1 + 1);
		}
		*///?} else {
		if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) return Integer.toString(key - GLFW.GLFW_KEY_0);
		if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) return Integer.toString(key - GLFW.GLFW_KEY_KP_0);
		//?}
		if (key == GLFW.GLFW_KEY_PERIOD || key == GLFW.GLFW_KEY_KP_DECIMAL) return ".";
		if (key == GLFW.GLFW_KEY_MINUS || key == GLFW.GLFW_KEY_KP_SUBTRACT) return "-";
		return null;
	}
}
