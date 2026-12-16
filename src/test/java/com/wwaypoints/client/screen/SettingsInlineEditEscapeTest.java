package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

final class SettingsInlineEditEscapeTest {
	private static final KeyEvent ESCAPE = TestKeyEvents.press(GLFW.GLFW_KEY_ESCAPE);

	@Test
	void escapeCancelsOnlyTheInPlaceEditAndLeavesTheNextEscapeToTheScreen() throws Exception {
		AtomicReference<Float> saved = new AtomicReference<>(50f);
		RangedFloatSlider slider = new RangedFloatSlider(0, 0, 200, 20, saved::get, saved::set, 0, 100, 1, v -> Component.empty(), 50);
		set(slider, "inlineEditing", true);
		set(slider, "inlineText", "62");

		assertTrue(SettingsKeyboardHandler.cancelFocusedInlineEdit(slider, ESCAPE), "Escape belongs to the edit while typing");
		assertFalse(slider.nativeInlineEditing());
		assertEquals(50f, saved.get(), "Cancelling must not commit the typed value");
		assertFalse(SettingsKeyboardHandler.cancelFocusedInlineEdit(slider, ESCAPE), "With no edit, Escape closes the screen as before");
	}

	private static void set(Object slider, String name, Object value) throws Exception {
		var field = slider.getClass().getDeclaredField(name);
		field.setAccessible(true);
		field.set(slider, value);
	}

	@Test
	void escapeWithoutAnInlineEditableFocusIsLeftAlone() {
		assertFalse(SettingsKeyboardHandler.cancelFocusedInlineEdit(null, ESCAPE));
	}
}
