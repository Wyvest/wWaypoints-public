package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.wwaypoints.client.TestMouseEvents;
import java.util.List;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class UiInlineNumberInputTest {
	@Test
	void finishingATypedValueSavesItAndReleasesFocus() throws Exception {
		float[] saved = {8f, 2f};
		var slider = new UiRangeSlider(0, 0, 200, 20, 0, 10, 1, 1, () -> saved[0], () -> saved[1], (start, end) -> {
			saved[0] = start;
			saved[1] = end;
		}, Component::empty);
		var screen = new AbstractContainerEventHandler() {
			@Override
			public List<? extends GuiEventListener> children() {
				return List.of(slider);
			}
		};
		int[] startBox = slider.nativeValueBox(true);
		slider.mouseClicked(TestMouseEvents.leftClick(startBox[0] + 1, startBox[1] + 1), false);
		var text = UiRangeSlider.class.getDeclaredField("inlineText");
		text.setAccessible(true);
		text.set(slider, "6");
		screen.setFocused(slider);

		UiInlineNumberInput.finishFocused(screen);

		assertEquals(6f, saved[0]);
		assertNull(screen.getFocused());
	}
}
