package com.wwaypoints.client;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatWaypointIntegrationTest {
	@Test
	void incomingSupplyDropMessageCreatesSupplyDropWhenEnabled() {
		ModConfig config = new ModConfig();
		config.hopliteEnabled = true;
		config.hopliteAutoSupplyDropWaypoints = true;
		AtomicReference<String> created = new AtomicReference<>();

		boolean allowed = ChatWaypointIntegration.handleIncomingMessage(
			Component.literal("Supply Drop at 12 34 56"),
			false,
			config,
			(x, z) -> created.set(x + "," + z)
		);

		assertTrue(allowed);
		assertEquals("12,56", created.get());
	}

	@Test
	void overlayMessagesDoNotCreateSupplyDrops() {
		ModConfig config = new ModConfig();
		config.hopliteEnabled = true;
		config.hopliteAutoSupplyDropWaypoints = true;
		AtomicReference<String> created = new AtomicReference<>();

		boolean allowed = ChatWaypointIntegration.handleIncomingMessage(
			Component.literal("Supply Drop at 12 34 56"),
			true,
			config,
			(x, z) -> created.set(x + "," + z)
		);

		assertTrue(allowed);
		assertEquals(null, created.get());
	}
}
