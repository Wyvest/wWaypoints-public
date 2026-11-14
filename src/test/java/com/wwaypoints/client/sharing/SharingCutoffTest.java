package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SharingCutoffTest {

	@BeforeEach void supported() {
		com.wwaypoints.client.screen.UiToast.clear();
		SharingLaunchGate.SHARED.assumeSupported();
		ClientMessageService.get().reset();
	}

	@AfterEach void restore() {
		com.wwaypoints.client.screen.UiToast.clear();
		ClientMessageService.get().reset();
		SharingLaunchGate.SHARED.forget();
	}

	@Test void cutoffDiscardsPendingOperatorMessagesAndRejectsLateDeliveries() {
		var messages = ClientMessageService.get();
		var message = new ClientMessage("a".repeat(32), ClientMessage.Kind.NORMAL, "Notice", "Backend notice");
		messages.deliver(message);
		assertTrue(messages.hasWaiting());
		SharingLaunchGate.SHARED.markDeprecated();
		assertTrue(SharingAvailability.outdated());
		assertNull(messages.next());
		messages.deliver(message);
		assertFalse(messages.hasWaiting());
		messages.acknowledge(message, "test-token");
		assertNull(messages.next());
	}

	@Test void notificationFilterIdentifiesOnlyBackendTopics() {
		for (String topic : new String[]{"backend", "connection", "delivery", "invitations", "folder-sync", "party", "preset-invitations"})
			assertTrue(SharingAvailability.backendNotice(topic), topic);
		for (String topic : new String[]{"status", "restrictions", "preview", "local-backup"})
			assertFalse(SharingAvailability.backendNotice(topic), topic);
		assertFalse(SharingAvailability.backendNotice(null));
	}

	@Test void cutoffRemovesQueuedBackendNoticesAndSuppressesLateOnesWithoutHidingLocalFeedback() {
		var level = com.wwaypoints.client.screen.UiToast.Level.WARN;
		var icon = com.wwaypoints.client.screen.UiToast.Icon.INFO;
		com.wwaypoints.client.screen.UiToast.post("connection", "Backend", "Reconnect", level, icon, 100L);
		com.wwaypoints.client.screen.UiToast.post("invitations", "Backend", "Invitation", level, icon, 101L);
		com.wwaypoints.client.screen.UiToast.post("status", "Local", "Saved", level, icon, 102L);
		assertEquals(3, com.wwaypoints.client.screen.UiToast.visible(103L).size());
		SharingLaunchGate.SHARED.markDeprecated();
		var visible = com.wwaypoints.client.screen.UiToast.visible(104L);
		assertEquals(1, visible.size());
		assertEquals("Saved", visible.get(0).text());
		for (String topic : new String[]{"backend", "connection", "delivery", "invitations", "folder-sync", "party", "preset-invitations"})
			com.wwaypoints.client.screen.UiToast.post(topic, "Backend", "Late", level, icon, 105L);
		assertEquals(1, com.wwaypoints.client.screen.UiToast.visible(106L).size());
	}
}
