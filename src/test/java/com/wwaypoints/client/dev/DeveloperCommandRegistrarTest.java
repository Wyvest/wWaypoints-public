package com.wwaypoints.client.dev;

import com.mojang.brigadier.CommandDispatcher;
import java.time.LocalDate;
import java.util.ArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeveloperCommandRegistrarTest {
	private final String previous = System.getProperty(DeveloperPreviewState.ENABLE_PROPERTY);
	@AfterEach void restore() {
		DeveloperPreviewState.setFreeUntil(null);
		DeveloperPreviewState.setTrialPreview(null);
		if (previous == null) System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		else System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, previous);
	}
	@Test void normalLaunchHasNoDevCommandOrPreview() {
		System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		var dispatcher = new CommandDispatcher<Object>();
		DeveloperCommandRegistrar.register(dispatcher, message -> fail(message));
		assertNull(dispatcher.getRoot().getChild("dev"));
		DeveloperPreviewState.setFreeUntil(LocalDate.of(2026, 10, 31));
		assertNull(DeveloperPreviewState.freeUntil());
		DeveloperPreviewState.setTrialPreview(true);
		assertNull(DeveloperPreviewState.trialPreview());
	}
	@Test void trialPreviewIsIndependentAndResetReturnsToServerPolicy() throws Exception {
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		var dispatcher = new CommandDispatcher<Object>();
		DeveloperCommandRegistrar.register(dispatcher, message -> { });
		var sharing = dispatcher.getRoot().getChild("dev").getChild("sharing");
		assertNotNull(sharing.getChild("exhausted").getCommand());
		assertNotNull(sharing.getChild("default").getCommand());
		dispatcher.execute("dev trial on", new Object());
		assertEquals(Boolean.TRUE, DeveloperPreviewState.trialPreview());
		assertNull(DeveloperPreviewState.freeUntil());
		dispatcher.execute("dev trial off", new Object());
		assertEquals(Boolean.FALSE, DeveloperPreviewState.trialPreview());
		dispatcher.execute("dev trial reset", new Object());
		assertNull(DeveloperPreviewState.trialPreview());
	}
	@Test void dateCommandChangesOnlySessionPreviewAndOffClearsIt() throws Exception {
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		var dispatcher = new CommandDispatcher<Object>();
		var messages = new ArrayList<String>();
		DeveloperCommandRegistrar.register(dispatcher, messages::add);
		assertEquals(1, dispatcher.execute("dev free until 2026-10-31", new Object()));
		assertEquals(LocalDate.of(2026, 10, 31), DeveloperPreviewState.freeUntil());
		assertTrue(DeveloperPreviewState.buttonLabel(DeveloperPreviewState.freeUntil()).contains("[available until Oct 31, 2026]"));
		assertEquals("Available until Oct 31, 2026", DeveloperPreviewState.expiryLabel(DeveloperPreviewState.freeUntil()));
		assertEquals(0, dispatcher.execute("dev free until 2026-02-30", new Object()));
		assertEquals(LocalDate.of(2026, 10, 31), DeveloperPreviewState.freeUntil());
		assertEquals(1, dispatcher.execute("dev", new Object()));
		assertTrue(messages.get(messages.size() - 1).contains("no free access"));
		assertEquals(1, dispatcher.execute("dev free off", new Object()));
		assertNull(DeveloperPreviewState.freeUntil());
	}
}
