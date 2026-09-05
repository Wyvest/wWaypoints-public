package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wwaypoints.protocol.WaypointsFeature;
import com.wwaypoints.protocol.WaypointsPolicyPayload;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

final class ServerFeaturePolicyTest {
	@AfterEach
	void resetPolicy() {
		ServerFeaturePolicy.reset();
	}

	@Test
	void defaultsToUnrestrictedAndUsesProtocolVersionOne() {
		assertEquals(1, WaypointsPolicyPayload.PROTOCOL_VERSION);
		assertTrue(ServerFeaturePolicy.allowsMod());
		for (WaypointsFeature feature : WaypointsFeature.values()) {
			assertTrue(ServerFeaturePolicy.allows(feature));
		}
	}

	@Test
	void appliesIndependentFeatureBits() {
		int mask = WaypointsFeature.SNEAK_MODIFICATIONS.mask() | WaypointsFeature.HOPLITE_HELPERS.mask();

		assertTrue(ServerFeaturePolicy.apply(new WaypointsPolicyPayload(mask)));

		assertFalse(ServerFeaturePolicy.allows(WaypointsFeature.SNEAK_MODIFICATIONS));
		assertFalse(ServerFeaturePolicy.allows(WaypointsFeature.HOPLITE_HELPERS));
		assertTrue(ServerFeaturePolicy.allows(WaypointsFeature.DEATH_WAYPOINTS));
	}

	@Test
	void entireModBitOverridesAllFeatureBits() {
		assertTrue(ServerFeaturePolicy.apply(new WaypointsPolicyPayload(WaypointsFeature.ENTIRE_MOD.mask())));
		for (WaypointsFeature feature : WaypointsFeature.values()) {
			assertFalse(ServerFeaturePolicy.allows(feature));
		}
	}

	@Test
	void rejectsMalformedAndUnsupportedPayloadsWithoutReplacingLastPolicy() {
		assertTrue(ServerFeaturePolicy.apply(new WaypointsPolicyPayload(WaypointsFeature.DEATH_WAYPOINTS.mask())));
		assertFalse(ServerFeaturePolicy.apply(new WaypointsPolicyPayload(99, 0, true)));
		assertFalse(ServerFeaturePolicy.apply(new WaypointsPolicyPayload(1, 0, false)));
		assertFalse(ServerFeaturePolicy.allows(WaypointsFeature.DEATH_WAYPOINTS));
	}

	@Test
	void notifiesIntegrationListenersOnApplyAndRestrictedReset() {
		AtomicInteger changes = new AtomicInteger();
		ServerFeaturePolicy.addListener(changes::incrementAndGet);

		ServerFeaturePolicy.apply(new WaypointsPolicyPayload(WaypointsFeature.ENTIRE_MOD.mask()));
		ServerFeaturePolicy.reset();

		assertEquals(2, changes.get());
	}
}
