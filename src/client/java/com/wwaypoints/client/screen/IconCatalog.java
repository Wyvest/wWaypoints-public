package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/** Keeps the item list only once every item was ready. Newer versions fill in item data when a world is joined. */
final class IconCatalog<T> {
	private List<T> complete;

	<I> List<T> get(Iterable<I> items, Predicate<I> ready, Function<I, T> entry) {
		if (complete != null) return complete;
		List<T> entries = new ArrayList<>();
		boolean allReady = true;
		for (I item : items) {
			if (!ready.test(item)) {
				allReady = false;
				continue;
			}
			T value = entry.apply(item);
			if (value != null) entries.add(value);
		}
		if (allReady) complete = entries;
		return entries;
	}
}
