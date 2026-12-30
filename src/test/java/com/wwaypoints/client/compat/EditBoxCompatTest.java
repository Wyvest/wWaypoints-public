package com.wwaypoints.client.compat;

import com.wwaypoints.client.screen.NumericInputScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Runs against the real edit box, so every Minecraft version has to agree. */
class EditBoxCompatTest {
	private final List<String> reported = new ArrayList<>();

	/** Older versions repeat the unchanged text whenever the caret moves, so only note a different value. */
	private void report(String value) {
		if (reported.isEmpty() || !reported.get(reported.size() - 1).equals(value)) reported.add(value);
	}

	private EditBox field(String value, Predicate<String> filter, Consumer<String> responder) {
		EditBox field = new EditBox(null, 0, 0, 100, 20, Component.literal("Value"));
		field.setValue(value);
		EditBoxCompat.setFilteredResponder(field, filter, responder);
		return field;
	}

	private static void select(EditBox field, int cursor, int anchor) {
		field.setCursorPosition(cursor);
		field.setHighlightPos(anchor);
	}

	@Test
	void rejectedTypingAndPastingKeepTheTextAndCaretWithoutReportingAChange() {
		EditBox field = field("1234", NumericInputScreen.intFilter(), this::report);
		select(field, 2, 2);
		field.insertText("a");
		field.insertText("5x6");
		assertEquals("1234", field.getValue());
		assertEquals(2, field.getCursorPosition());
		assertEquals("", field.getHighlighted());
		assertEquals(List.of(), reported);
		field.insertText("9");
		assertEquals("12934", field.getValue());
		assertEquals(List.of("12934"), reported);
	}

	@Test
	void rejectedTypingKeepsTheSelectionSoTheNextDigitReplacesIt() {
		EditBox field = field("64", NumericInputScreen.intFilter(), this::report);
		select(field, 2, 0);
		field.insertText("a");
		assertEquals("64", field.getHighlighted());
		field.insertText("5");
		assertEquals("5", field.getValue());
		assertEquals(List.of("5"), reported);
	}

	@Test
	void acceptedEditsAreReportedInOrder() {
		EditBox field = field("", NumericInputScreen.floatFilter(), this::report);
		field.insertText("1");
		field.insertText(".");
		field.insertText(".");
		field.insertText("5");
		field.deleteChars(-1);
		field.setValue("-2.5");
		field.setValue("");
		assertEquals(List.of("1", "1.", "1.5", "1.", "-2.5", ""), reported);
	}

	@Test
	void aResponderMayPutAnotherValueBack() {
		EditBox[] box = new EditBox[1];
		box[0] = field("7", NumericInputScreen.intFilter(), value -> {
			report(value);
			if (!value.equals("7")) box[0].setValue("7");
		});
		box[0].insertText("8");
		box[0].insertText("x");
		assertEquals("7", box[0].getValue());
		assertEquals(List.of("78", "7"), reported);
	}
}
