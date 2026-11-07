package com.wwaypoints.client.compat;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.function.BooleanSupplier;

/** Dispatches input to vanilla-typed screens and widgets across input API generations. */
public final class InputCompat {
	private static final ThreadLocal<Boolean> LEGACY_DOUBLE_CLICK = new ThreadLocal<>();

	private InputCompat() {
	}

	public static boolean mouseClicked(GuiEventListener target, MouseButtonEvent event, boolean doubleClick) {
		if (target == null || event == null) return false;
		//? if >=1.21.9 {
		return target.mouseClicked(event, doubleClick);
		//?} else {
		/*return withLegacyDoubleClick(doubleClick,
			() -> target.mouseClicked(event.x(), event.y(), event.button()));
		*///?}
	}

	public static boolean mouseReleased(GuiEventListener target, MouseButtonEvent event) {
		if (target == null || event == null) return false;
		//? if >=1.21.9 {
		return target.mouseReleased(event);
		//?} else
		//return target.mouseReleased(event.x(), event.y(), event.button());
	}

	public static boolean mouseDragged(GuiEventListener target, MouseButtonEvent event, double dragX, double dragY) {
		if (target == null || event == null) return false;
		//? if >=1.21.9 {
		return target.mouseDragged(event, dragX, dragY);
		//?} else
		//return target.mouseDragged(event.x(), event.y(), event.button(), dragX, dragY);
	}

	public static boolean keyPressed(GuiEventListener target, KeyEvent event) {
		if (target == null || event == null) return false;
		//? if >=1.21.9 {
		return target.keyPressed(event);
		//?} else
		//return target.keyPressed(event.key(), event.scancode(), event.modifiers());
	}

	public static boolean isShiftDown(KeyEvent event) {
		//? if >=26.3 {
		/*return com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
			|| com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT);
		*///?} else {
		return event != null && (event.modifiers() & org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT) != 0;
		//?}
	}

	public static boolean keyReleased(GuiEventListener target, KeyEvent event) {
		if (target == null || event == null) return false;
		//? if >=1.21.9 {
		return target.keyReleased(event);
		//?} else
		//return target.keyReleased(event.key(), event.scancode(), event.modifiers());
	}

	public static boolean charTyped(GuiEventListener target, CharacterEvent event) {
		if (target == null || event == null) return false;
		//? if >=1.21.9 {
		return target.charTyped(event);
		//?} else
		//return target.charTyped(event.codepoint(), event.modifiers());
	}

	/** Keeps the later event API's double-click flag intact while legacy containers dispatch scalar events. */
	static boolean withLegacyDoubleClick(boolean doubleClick, BooleanSupplier action) {
		Boolean previous = LEGACY_DOUBLE_CLICK.get();
		LEGACY_DOUBLE_CLICK.set(doubleClick);
		try {
			return action.getAsBoolean();
		} finally {
			if (previous == null) {
				LEGACY_DOUBLE_CLICK.remove();
			} else {
				LEGACY_DOUBLE_CLICK.set(previous);
			}
		}
	}

	static Boolean legacyDoubleClick() {
		return LEGACY_DOUBLE_CLICK.get();
	}
}
