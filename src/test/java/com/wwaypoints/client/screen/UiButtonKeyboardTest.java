package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;
import static org.junit.jupiter.api.Assertions.*;

class UiButtonKeyboardTest {
	@Test void focusedActionsSupportEnterAndSpace() {
		AtomicInteger presses = new AtomicInteger();
		UiButton button = new UiButton(0, 0, 80, 20, Component.literal("Import"), presses::incrementAndGet);
		button.setFocused(true);
		for (int key : new int[]{GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE}) {
			assertTrue(button.keyPressed(TestKeyEvents.press(key)));
		}
		assertEquals(3, presses.get());
	}

	@Test void enterLeavesAMessageButtonInChargeOfItsOwnAction() {
		UiButton update = new UiButton(0, 0, 80, 20, Component.literal("Get update"), () -> { });
		assertTrue(ClientMessageScreen.enterAcknowledges(null));
		assertFalse(ClientMessageScreen.enterAcknowledges(update));
		update.active = false;
		assertTrue(ClientMessageScreen.enterAcknowledges(update));
	}

	@Test void hiddenDisabledOrUnfocusedActionsDoNotActivate() {
		AtomicInteger presses = new AtomicInteger();
		UiButton button = new UiButton(0, 0, 80, 20, Component.literal("Import"), presses::incrementAndGet);
		KeyEvent enter = TestKeyEvents.press(GLFW.GLFW_KEY_ENTER);
		assertFalse(button.keyPressed(enter));
		button.setFocused(true);
		button.active = false;
		assertFalse(button.keyPressed(enter));
		button.active = true;
		WidgetVisibility.set(button, false);
		assertFalse(button.keyPressed(enter));
		assertEquals(0, presses.get());
	}
	@Test void iconChoiceButtonsSupportKeyboardWithoutActivatingDisabledControls() {
		AtomicInteger presses = new AtomicInteger();
		UiIconButton button = new UiIconButton(0, 0, 100, 20, presses::incrementAndGet, () -> "minecraft:stone", () -> Component.literal("Stone"));
		button.setFocused(true);
		assertTrue(button.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_ENTER)));
		button.active = false;
		assertFalse(button.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_SPACE)));
		assertEquals(1, presses.get());
	}

}
