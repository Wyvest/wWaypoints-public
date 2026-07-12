package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointIconAlphaRegistryTest {
	@Test
	void unknownAndNullStatesHaveNoRegisteredAlpha() {
		assertEquals(-1, WaypointIconAlphaRegistry.alphaFor(null));
		assertEquals(-1, WaypointIconAlphaRegistry.alphaFor(new Object()));
	}

	@Test
	void registeredAlphaIsAvailableWithoutChangingTheStateObject() {
		Object state = new Object();
		WaypointIconAlphaRegistry.register(state, 127);

		assertEquals(127, WaypointIconAlphaRegistry.alphaFor(state));
	}

	@Test
	void registeredAlphaIsClampedToByteRange() {
		Object low = new Object();
		Object high = new Object();
		WaypointIconAlphaRegistry.register(low, -20);
		WaypointIconAlphaRegistry.register(high, 900);

		assertEquals(0, WaypointIconAlphaRegistry.alphaFor(low));
		assertEquals(255, WaypointIconAlphaRegistry.alphaFor(high));
	}
}
