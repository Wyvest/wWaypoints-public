package com.wwaypoints.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.components.EditBox;

/** A typed name that outlives its text field, which is rebuilt whenever the list scrolls or resizes. */
final class InlineRenameDraft {
	private String text;
	private int cursor;

	void capture(EditBox field) {
		text = field.getValue();
		cursor = field.getCursorPosition();
	}

	/** Typing only changes the draft; nothing is saved before {@link #finish}. */
	void follow(EditBox field) {
		field.setResponder(value -> capture(field));
	}

	void finish(boolean commit, String savedName, Consumer<String> save) {
		String name = textOr("").trim();
		clear();
		if (commit && !name.isEmpty() && !name.equals(savedName)) save.accept(name);
	}

	String textOr(String savedName) {
		return text != null ? text : savedName;
	}

	void restore(EditBox field, String savedName) {
		field.setValue(textOr(savedName));
		field.setCursorPosition(text != null ? cursor : field.getValue().length());
		field.setHighlightPos(field.getCursorPosition());
	}

	void clear() {
		text = null;
		cursor = 0;
	}
}
