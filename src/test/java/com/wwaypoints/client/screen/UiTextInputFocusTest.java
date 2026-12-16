package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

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
		EditBox input = new TestEditBox();
		input.setFocused(true);
		WidgetVisibility.set(input, false);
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
			EditBox input = new TestEditBox();
			inputs.add(input);
			return input;
		}
	}

	// Keep native hit testing, but isolate focus policy from Minecraft's input
	// subsystem, which EditBox.setFocused requires starting in 26.2.
	private static final class TestEditBox extends com.wwaypoints.client.compat.CompatEditBox {
		private boolean focused;

		TestEditBox() {
			super(null, 10, 10, 100, 20, Component.empty());
		}

		@Override public void setFocused(boolean focused) { this.focused = focused; }
		@Override public boolean isFocused() { return focused; }
	}
}
