package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The dev session shortcut must stay inert unless a launch explicitly opts in. The unit-test JVM is
 * not a Fabric development environment, so even with the property set the gate must refuse it; this
 * is the property that keeps a released build from ever attaching to a session.
 */
class SharingDevModeTest {
	private static final String PROP = "wwaypoints.devSessionToken";

	@Test void noPropertyMeansNoDevSession() {
		String prior = System.getProperty(PROP);
		System.clearProperty(PROP);
		try {
			assertEquals("", SharingDevMode.sessionToken());
			assertFalse(SharingDevMode.active());
		} finally {
			if (prior != null) System.setProperty(PROP, prior);
		}
	}

	@Test void propertyAloneDoesNotActivateOutsideADevelopmentEnvironment() {
		String prior = System.getProperty(PROP);
		System.setProperty(PROP, "pretend-token");
		try {
			// A real build never runs in a development environment, so the gate returns empty here
			// regardless of the property. (The unit-test JVM is likewise not a dev environment.)
			assertEquals("", SharingDevMode.sessionToken(), "dev session must require a development environment");
			assertFalse(SharingDevMode.active());
		} finally {
			if (prior != null) System.setProperty(PROP, prior); else System.clearProperty(PROP);
		}
	}
}
