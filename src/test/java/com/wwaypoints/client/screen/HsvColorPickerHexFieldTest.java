package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatEditBox;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HsvColorPickerHexFieldTest {
	private static final int PICKED = 0x3366CC;

	@Test
	void aColorPickedWithTheMouseReplacesTheTextOfAFocusedField() {
		var field = new HexField(true, "#FF0000");
		HsvColorPickerScreen.syncHexField(field, PICKED, true);
		assertEquals(HexColorText.format(PICKED), field.getValue());
	}

	@Test
	void typingIsNotRewritten() {
		for (String typed : new String[]{"#33", "3366cc"}) {
			var field = new HexField(true, typed);
			HsvColorPickerScreen.syncHexField(field, PICKED, false);
			assertEquals(typed, field.getValue());
		}
	}

	@Test
	void anUnfocusedFieldAlwaysShowsTheColor() {
		for (boolean mouse : new boolean[]{true, false}) {
			var field = new HexField(false, "#FF0000");
			HsvColorPickerScreen.syncHexField(field, PICKED, mouse);
			assertEquals(HexColorText.format(PICKED), field.getValue());
		}
	}

	/** Focusing a real text field needs a running client on newer versions. */
	private static final class HexField extends CompatEditBox {
		private final boolean focused;

		HexField(boolean focused, String text) {
			super(null, 0, 0, 100, 20, Component.empty());
			this.focused = focused;
			setValue(text);
		}

		@Override public boolean isFocused() { return focused; }
	}
}
