package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeathWaypointArrivalTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";

	@Test
	void aLivingPlayerInTheMarkersDimensionCanArrive() {
		assertTrue(DeathWaypointRuntime.allowsArrivalDeletion(false, false, NETHER, NETHER));
	}

	@Test
	void waitingToRespawnIsNotAnArrival() {
		assertFalse(DeathWaypointRuntime.allowsArrivalDeletion(true, false, OVERWORLD, OVERWORLD));
		assertFalse(DeathWaypointRuntime.allowsArrivalDeletion(false, true, OVERWORLD, OVERWORLD));
	}

	@Test
	void browsingAnotherDimensionIsNotAnArrival() {
		assertFalse(DeathWaypointRuntime.allowsArrivalDeletion(false, false, NETHER, OVERWORLD));
	}
}
