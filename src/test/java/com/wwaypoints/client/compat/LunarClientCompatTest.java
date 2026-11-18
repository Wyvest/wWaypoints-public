package com.wwaypoints.client.compat;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LunarClientCompatTest {
	@Test
	void detectsLunarBundledRuntime() {
		assertTrue(LunarClientCompat.detect(
			"C:\\Users\\player\\.lunarclient\\jre\\abc\\zulu25-jre", List.of()));
	}

	@Test
	void detectsLunarLauncherProperties() {
		assertTrue(LunarClientCompat.detect("/usr/lib/jvm/java-25", List.of("java.version", "lunar.webosr.url")));
	}

	@Test
	void ignoresOrdinaryLaunchers() {
		assertFalse(LunarClientCompat.detect("C:\\Program Files\\Java\\jdk-25",
			List.of("java.version", "fabric.development", "user.dir")));
	}
}
