package com.wwaypoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DefaultLabelNameSanitizerTest {
	@Test
	void sanitizeStoredKeepsExistingLoadBehavior() {
		assertEquals("", DefaultLabelNameSanitizer.sanitizeStored(null));
		assertEquals("", DefaultLabelNameSanitizer.sanitizeStored(" <default empty> "));
		assertEquals("Home", DefaultLabelNameSanitizer.sanitizeStored(" Home "));
		assertEquals("x".repeat(128), DefaultLabelNameSanitizer.sanitizeStored("x".repeat(129)));
	}
}
