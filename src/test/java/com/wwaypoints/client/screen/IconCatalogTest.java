package com.wwaypoints.client.screen;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IconCatalogTest {
	private static final List<String> ITEMS = List.of("stone", "dirt", "sand");
	private final Set<String> loaded = new HashSet<>();
	private final AtomicInteger built = new AtomicInteger();
	private final IconCatalog<String> catalog = new IconCatalog<>();

	private List<String> open() {
		return catalog.get(ITEMS, loaded::contains, item -> {
			assertTrue(loaded.contains(item), "Building an item without its data fails");
			built.incrementAndGet();
			return "icon:" + item;
		});
	}

	@Test
	void openingBeforeAWorldIsLoadedIsEmptyAndWorksAfterJoining() {
		assertEquals(List.of(), open());
		loaded.add("dirt");
		assertEquals(List.of("icon:dirt"), open());
		loaded.addAll(ITEMS);
		assertEquals(List.of("icon:stone", "icon:dirt", "icon:sand"), open());
	}

	@Test
	void theFullListIsBuiltOnceInOrder() {
		loaded.addAll(ITEMS);
		List<String> first = open();
		assertEquals(List.of("icon:stone", "icon:dirt", "icon:sand"), first);
		assertSame(first, open());
		assertEquals(3, built.get());
	}
}
