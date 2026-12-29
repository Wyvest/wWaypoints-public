package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.List;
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
	void aPresetRenameIsHandedToTheRebuiltList() {
		var draft = new InlineRenameDraft();
		EditBox first = field();
		first.setValue("My base");
		first.setCursorPosition(2);

		PresetRename rename = PresetRename.open("preset", draft, first, 48);
		EditBox rebuilt = field();
		rename.draft().restore(rebuilt, "Saved");

		assertEquals("preset", rename.presetId());
		assertEquals(48, rename.scroll());
		assertEquals("My base", rebuilt.getValue());
		assertEquals(2, rebuilt.getCursorPosition());
		assertEquals("My base", PresetRename.open("preset", draft, null, 0).draft().textOr("Saved"), "Row out of view");
	}

	@Test
	void nothingIsHandedOverWithoutAnOpenRename() {
		assertNull(PresetRename.open(null, new InlineRenameDraft(), null, 48));
	}

	@Test
	void settingsHandsTheRenameOverBeforeTheNewListIsBuilt() throws java.io.IOException {
		var dir = java.nio.file.Path.of("src/client/java/com/wwaypoints/client/screen");
		String reset = java.nio.file.Files.readString(dir.resolve("SettingsInitCoordinator.java"));
		int saved = reset.indexOf("embeddedPresetLibrary.openRename()");
		assertTrue(saved > 0 && saved < reset.indexOf("embeddedPresetLibrary = null"));
		String build = java.nio.file.Files.readString(dir.resolve("SettingsPageRouter.java"));
		int resumed = build.indexOf("embeddedPresetLibrary.resumeRename(");
		assertTrue(resumed > 0 && resumed < build.indexOf("embeddedPresetLibrary.initEmbedded("));
	}

	private static EditBox typed(InlineRenameDraft draft, String text) {
		EditBox field = field();
		field.setValue("Old");
		draft.follow(field);
		field.setCursorPosition(3);
		field.setHighlightPos(3);
		for (String letter : text.split("")) field.insertText(letter);
		return field;
	}

	@Test
	void typingThenEscapeSavesNothing() {
		List<String> saved = new ArrayList<>();
		var draft = new InlineRenameDraft();
		assertEquals("Old base", typed(draft, " base").getValue());
		draft.finish(false, "Old", saved::add);
		draft.finish(true, "Old", saved::add);
		assertEquals(List.of(), saved);
	}

	@Test
	void enterSavesTheFinalNameOnce() {
		List<String> saved = new ArrayList<>();
		var draft = new InlineRenameDraft();
		typed(draft, " base ");
		assertEquals(List.of(), saved);
		draft.finish(true, "Old", saved::add);
		draft.finish(true, "Old", saved::add);
		assertEquals(List.of("Old base"), saved);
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
