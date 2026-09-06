package com.wwaypoints.client.screen;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiTextInputFocusTest {
	@Test
	void blankAreaClickClearsBothTextFieldAndScreenFocus() {
		TestScreen screen = new TestScreen();
		EditBox input = screen.input();
		screen.setFocused(input);
		UiTextInputFocus.blurOutside(screen, 200, 200);
		assertFalse(input.isFocused());
		assertNull(screen.getFocused());
	}

	@Test
	void insideClickKeepsTypingAndOtherFocusedInputsAreCleared() {
		TestScreen screen = new TestScreen();
		EditBox input = screen.input();
		screen.setFocused(input);
		UiTextInputFocus.blurOutside(screen, 15, 15);
		assertTrue(input.isFocused());
		// Some custom screens set field focus directly without updating the screen.
		screen.setFocused(null);
		input.setFocused(true);
		UiTextInputFocus.blurOutside(screen, 200, 200);
		assertFalse(input.isFocused());
	}

	@Test
	void hiddenInputCannotRetainFocusAtItsOldBounds() {
		EditBox input = new EditBox(null, 10, 10, 100, 20, Component.empty());
		input.setFocused(true);
		input.visible = false;
		assertTrue(UiTextInputFocus.blurOutside(input, 15, 15));
		assertFalse(input.isFocused());
	}

	private static final class TestScreen extends net.minecraft.client.gui.components.events.AbstractContainerEventHandler {
		private final java.util.List<EditBox> inputs = new java.util.ArrayList<>();

		@Override
		public java.util.List<EditBox> children() {
			return inputs;
		}

		EditBox input() {
			EditBox input = new EditBox(null, 10, 10, 100, 20, Component.empty());
			inputs.add(input);
			return input;
		}
	}
}
