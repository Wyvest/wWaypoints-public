package com.wwaypoints.client.screen;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaypointListSearchBoxTest {
	private static SearchEditBoxFactory.WaypointSearch field(int width) {
		return new SearchEditBoxFactory.WaypointSearch(null, 0, 0, width, 20, Component.literal("Search"), 36);
	}

	@Test
	void keepsBothEndsOfASelectionEvenWhenTheSameTextRepeats() {
		for (int anchor : new int[]{0, 2, 4}) {
			var source = field(104);
			source.setValue("ababab");
			source.setCursorPosition(2);
			source.setHighlightPos(anchor);
			var target = field(32);
			SearchEditBoxFactory.restore(target, source);
			SearchEditBoxFactory.setBounds(target, 10, 10, 118, 20);
			assertEquals("ababab", target.getValue());
			assertEquals(2, target.getCursorPosition());
			assertEquals(anchor == 2 ? "" : "ab", target.getHighlighted());
			target.insertText("X");
			assertEquals(switch (anchor) {
				case 0 -> "Xabab";
				case 2 -> "abXabab";
				default -> "abXab";
			}, target.getValue());
		}
	}

	@Test
	void fittingTheEditorOrMapWidthDoesNotFilterAgain() {
		var input = field(32);
		input.setValue("Hilltop Mine");
		input.setCursorPosition(12);
		input.setHighlightPos(0);
		AtomicInteger changes = new AtomicInteger();
		input.setResponder(value -> changes.incrementAndGet());
		for (int width : new int[]{56, 118, 118, 18, 32, 104}) {
			SearchEditBoxFactory.setBounds(input, 10, 10, width, 20);
			assertEquals("Hilltop Mine", input.getHighlighted());
			assertEquals(12, input.getCursorPosition());
			assertEquals(width, input.getWidth());
			assertEquals(width - (width < 46 ? 10 : 30), input.getInnerWidth());
		}
		assertEquals(0, changes.get());
	}
}
