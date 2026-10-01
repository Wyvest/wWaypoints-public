package com.wwaypoints.client.dev;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeveloperDiagnosticsTest {
	private final String previousDev = System.getProperty(DeveloperPreviewState.ENABLE_PROPERTY);
	private final String previousTiming = System.getProperty(DeveloperDiagnostics.PARTY_TIMING_PROPERTY);

	@BeforeEach void clear() {
		DeveloperDiagnostics.reset();
		System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		System.clearProperty(DeveloperDiagnostics.PARTY_TIMING_PROPERTY);
	}

	@AfterEach void restore() {
		DeveloperDiagnostics.reset();
		restoreProperty(DeveloperPreviewState.ENABLE_PROPERTY, previousDev);
		restoreProperty(DeveloperDiagnostics.PARTY_TIMING_PROPERTY, previousTiming);
	}

	@Test void normalLaunchIsQuietAndCannotEnableDevelopmentOverride() {
		assertFalse(DeveloperDiagnostics.showPartyTiming());
		DeveloperDiagnostics.setShowPartyTiming(true);
		assertFalse(DeveloperDiagnostics.showPartyTiming());
	}

	@Test void devToggleOverridesLaunchDefaultUntilReset() {
		System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
		System.setProperty(DeveloperDiagnostics.PARTY_TIMING_PROPERTY, "true");
		assertTrue(DeveloperDiagnostics.showPartyTiming());
		DeveloperDiagnostics.setShowPartyTiming(false);
		assertFalse(DeveloperDiagnostics.showPartyTiming());
		assertEquals("true", System.getProperty(DeveloperDiagnostics.PARTY_TIMING_PROPERTY));
		DeveloperDiagnostics.reset();
		assertTrue(DeveloperDiagnostics.showPartyTiming());
		System.setProperty(DeveloperDiagnostics.PARTY_TIMING_PROPERTY, "false");
		DeveloperDiagnostics.setShowPartyTiming(true);
		assertTrue(DeveloperDiagnostics.showPartyTiming());
		DeveloperDiagnostics.reset();
		assertFalse(DeveloperDiagnostics.showPartyTiming());
	}

	private static void restoreProperty(String name, String previous) {
		if (previous == null) System.clearProperty(name);
		else System.setProperty(name, previous);
	}
}
