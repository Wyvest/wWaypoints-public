package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IconSearchQueryTest {
	@Test void matchesLocalizedNamesByWordsAndStillAcceptsResourceIds() {
		String item = "block of diamond minecraft:diamond_block";
		assertTrue(IconSearchQuery.matches(item, "diamond block"));
		assertTrue(IconSearchQuery.matches(item, "minecraft:diamond_block"));
		assertTrue(IconSearchQuery.matches(item, " diamond   block "));
		assertTrue(IconSearchQuery.matches(item, ""));
		assertFalse(IconSearchQuery.matches(item, "diamond sword"));
	}
}
