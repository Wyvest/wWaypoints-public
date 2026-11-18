package com.wwaypoints.client.compat;

import java.util.Locale;

/**
 * Detects Lunar Client, whose Block Outline mod draws its box from the vanilla block outline.
 *
 * <p>Lunar is closed source and exposes no API, so detection uses what its launcher always sets:
 * the game runs on the JRE Lunar bundles under {@code .lunarclient}, and the launcher passes
 * {@code lunar.*} system properties. Either is enough.
 */
public final class LunarClientCompat {
	private static final boolean DETECTED = detect(System.getProperty("java.home", ""),
		System.getProperties().stringPropertyNames());

	private LunarClientCompat() {
	}

	public static boolean detected() {
		return DETECTED;
	}

	static boolean detect(String javaHome, Iterable<String> propertyNames) {
		String home = javaHome == null ? "" : javaHome.replace('\\', '/').toLowerCase(Locale.ROOT);
		if (home.contains("/.lunarclient/")) return true;
		for (String name : propertyNames) {
			if (name != null && name.toLowerCase(Locale.ROOT).startsWith("lunar.")) return true;
		}
		return false;
	}
}
