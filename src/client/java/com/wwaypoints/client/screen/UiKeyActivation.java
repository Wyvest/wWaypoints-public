package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

/** Standard activation keys shared by the custom controls. */
final class UiKeyActivation {
	private UiKeyActivation() {}
	static boolean isActivation(KeyEvent event) {
		return event != null && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER || event.key() == GLFW.GLFW_KEY_SPACE);
	}
	static boolean canActivate(AbstractWidget widget, KeyEvent event) {
		return widget.isFocused() && widget.active && WidgetVisibility.get(widget) && isActivation(event);
	}
}
