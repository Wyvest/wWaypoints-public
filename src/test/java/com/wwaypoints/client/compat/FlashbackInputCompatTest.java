package com.wwaypoints.client.compat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlashbackInputCompatTest {
	@BeforeEach
	void reset() {
		Replay.active = true;
		ImGui.io.keyboard = ImGui.io.text = false;
		ImGui.fail = false;
	}

	@Test
	void captureUsesTheSameImGuiSignalsAsFlashbackInsteadOfMinecraftScreen() throws Exception {
		var hooks = FlashbackInputCompat.bind(Replay.class);
		assertFalse(hooks.keyboardCaptured());
		ImGui.io.text = true;
		assertTrue(hooks.keyboardCaptured());
		ImGui.io.text = false;
		ImGui.io.keyboard = true;
		assertTrue(hooks.keyboardCaptured());
	}

	@Test
	void aHiddenEditorDoesNotSuppressGameplay() throws Exception {
		var hooks = FlashbackInputCompat.bind(Replay.class);
		ImGui.io.text = true;
		Replay.active = false;
		assertFalse(hooks.keyboardCaptured());
		Replay.active = true;
		assertTrue(hooks.keyboardCaptured());
	}

	@Test
	void unavailableContextDoesNotBreakOrdinaryKeybinds() throws Exception {
		var hooks = FlashbackInputCompat.bind(Replay.class);
		ImGui.fail = true;
		assertFalse(hooks.keyboardCaptured());
		assertFalse(FlashbackInputCompat.keyboardCaptured()); // Optional dependency absent in unit tests.
	}

	public static final class Replay {
		static boolean active;
		public static boolean isActive() { return active; }
		public static IO getIO() { return ImGui.getIO(); }
	}

	@Test
	void captureSurvivesFlashbackRestoringTheGlobalImGuiContextAfterDrawing() throws Exception {
		var hooks = FlashbackInputCompat.bind(Replay.class);
		ImGui.io.text = true;
		// Replay has no global context accessor. The bridge must use its stored IO directly.
		assertTrue(hooks.keyboardCaptured());
	}

	public static final class ImGui {
		static final IO io = new IO();
		static boolean fail;
		public static IO getIO() {
			if (fail) throw new IllegalStateException("Context unavailable");
			return io;
		}
	}

	public static final class IO {
		boolean keyboard;
		boolean text;
		public boolean getWantCaptureKeyboard() { return keyboard; }
		public boolean getWantTextInput() { return text; }
	}
}
