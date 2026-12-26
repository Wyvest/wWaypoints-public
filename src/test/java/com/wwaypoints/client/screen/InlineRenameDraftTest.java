package com.wwaypoints.client.screen;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InlineRenameDraftTest {
	private static EditBox field() {
		return new SearchEditBoxFactory.WaypointSearch(null, 0, 0, 200, 20, Component.literal("Name"), 36);
	}

	@Test
	void typedNameAndCaretSurviveARebuiltField() {
		var draft = new InlineRenameDraft();
		EditBox first = field();
		draft.restore(first, "Saved");
		assertEquals("Saved", first.getValue());
		assertEquals(5, first.getCursorPosition());
		first.setValue("My base");
		first.setCursorPosition(2);
		first.setHighlightPos(2);
		draft.capture(first);

		EditBox rebuilt = field();
		draft.restore(rebuilt, "Saved");
		rebuilt.insertText("X");
		assertEquals("MyX base", rebuilt.getValue());
		assertEquals("My base", draft.textOr(""), "Still available while the row is scrolled out of view");
	}

	@Test
	void finishingTheRenameForgetsTheDraft() {
		var draft = new InlineRenameDraft();
		EditBox first = field();
		first.setValue("");
		draft.capture(first);
		assertEquals("", draft.textOr("Saved"), "A cleared field stays cleared");
		draft.clear();
		assertEquals("Another preset", draft.textOr("Another preset"));
	}
}
