package com.wwaypoints.client.screen;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsSearchBoxFactoryTest {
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
		SettingsSearchBoxFactory.keepCaret(rebuilt, edited);
		rebuilt.insertText("X");
		assertEquals("UIX Scale", rebuilt.getValue());
	}

	@Test
	void aClearedQueryIsNotBroughtBackByTheOldField() {
		EditBox rebuilt = field("");
		SettingsSearchBoxFactory.keepCaret(rebuilt, field("UI Scale"));
		assertEquals("", rebuilt.getValue());
		SettingsSearchBoxFactory.keepCaret(rebuilt, null);
		assertEquals("", rebuilt.getValue());
	}
}
