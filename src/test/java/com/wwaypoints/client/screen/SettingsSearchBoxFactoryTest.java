package com.wwaypoints.client.screen;

import java.util.List;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import static org.junit.jupiter.api.Assertions.*;

class SettingsSearchBoxFactoryTest {
	private static AbstractContainerEventHandler screen() {
		return new AbstractContainerEventHandler() {
			@Override public List<? extends GuiEventListener> children() { return List.of(); }
		};
	}

	private static EditBox field(String value) {
		var field = new SearchEditBoxFactory.WaypointSearch(null, 0, 0, 200, 20, Component.literal("Search"), 36);
		field.setValue(value);
		return field;
	}

	@Test
	void typingInTheMiddleOfAQueryContinuesThere() {
		EditBox edited = field("U Scale");
		edited.setCursorPosition(1);
		edited.setHighlightPos(1);
		edited.insertText("I");

		EditBox rebuilt = field("UI Scale");
		SettingsSearchBoxFactory.carryOver(screen(), rebuilt, edited);
		rebuilt.insertText("X");
		assertEquals("UIX Scale", rebuilt.getValue());
	}

	@Test
	void arrowKeysReachTheRebuiltField() {
		var screen = screen();
		EditBox edited = field("scale");
		screen.setFocused(edited);
		EditBox rebuilt = field("scale");
		SettingsSearchBoxFactory.carryOver(screen, rebuilt, edited);

		assertSame(rebuilt, screen.getFocused());
		assertFalse(edited.isFocused());
		assertTrue(screen.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_LEFT)));
		assertEquals(4, rebuilt.getCursorPosition());
	}

	@Test
	void focusElsewhereIsLeftAlone() {
		var screen = screen();
		EditBox other = field("name");
		screen.setFocused(other);
		SettingsSearchBoxFactory.carryOver(screen, field("scale"), field("scale"));
		assertSame(other, screen.getFocused());
	}

	@Test
	void aClearedQueryIsNotBroughtBackByTheOldField() {
		EditBox rebuilt = field("");
		SettingsSearchBoxFactory.carryOver(screen(), rebuilt, field("UI Scale"));
		assertEquals("", rebuilt.getValue());
		SettingsSearchBoxFactory.carryOver(screen(), rebuilt, null);
		assertEquals("", rebuilt.getValue());
	}
}
