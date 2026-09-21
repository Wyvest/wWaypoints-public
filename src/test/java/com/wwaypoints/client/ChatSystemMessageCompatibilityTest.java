package com.wwaypoints.client;

import com.wwaypoints.client.compat.ChatCompat;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the adapter against the native chat API rather than duplicating its version guard. */
final class ChatSystemMessageCompatibilityTest {
	@Test
	void processesServerResponsesAndExcludesOverlayOrLocalMessages() {
		boolean separateOverlayHandler;
		try {
			ChatListener.class.getDeclaredMethod("handleOverlay", Component.class);
			separateOverlayHandler = true;
		} catch (NoSuchMethodException legacyOverlayFlag) {
			separateOverlayHandler = false;
		}
		assertTrue(ChatCompat.isServerSystemMessage(separateOverlayHandler),
			"Incoming server party responses must reach roster detection and suppression");
		assertFalse(ChatCompat.isServerSystemMessage(!separateOverlayHandler),
			"Overlay messages (legacy) and local messages (26.1+) must not become party evidence");
	}
}
