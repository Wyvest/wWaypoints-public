package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The dev session shortcut must stay inert unless a launch explicitly opts in. The guarantee that
 * matters is about a shipped jar, which is not a development environment, so these tests state that
 * environment rather than assuming the test JVM is one: Loom reports a development environment on
 * the Quilt targets and not on the Fabric ones, so an ambient assertion pinned nothing on Quilt and
 * failed there.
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
		withProperty("pretend-token", () -> {
			assertEquals("", SharingDevMode.sessionToken(() -> false),
				"dev session must require a development environment");
			assertFalse(SharingDevMode.active(() -> false));
		});
	}

	/** The mirror image: the gate is the only thing holding the property back, so it must be load-bearing. */
	@Test void aDevelopmentLaunchWithThePropertyActivates() {
		withProperty("  pretend-token  ", () -> {
			assertEquals("pretend-token", SharingDevMode.sessionToken(() -> true));
			assertTrue(SharingDevMode.active(() -> true));
		});
	}

	@Test void aDevelopmentLaunchWithoutThePropertyStaysInert() {
		String prior = System.getProperty(PROP);
		System.clearProperty(PROP);
		try {
			assertEquals("", SharingDevMode.sessionToken(() -> true));
			assertFalse(SharingDevMode.active(() -> true));
		} finally {
			if (prior != null) System.setProperty(PROP, prior);
		}
	}

	private static void withProperty(String value, Runnable body) {
		String prior = System.getProperty(PROP);
		System.setProperty(PROP, value);
		try {
			body.run();
		} finally {
			if (prior != null) System.setProperty(PROP, prior); else System.clearProperty(PROP);
		}
	}
}
