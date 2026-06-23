package com.wwaypoints.client;

import java.util.List;

public final class PinnedItems {
	private PinnedItems() {
	}

	/**
	 * Toggles a trimmed identifier at the front of a bounded MRU-style list.
	 *
	 * @return {@code true} when the identifier was pinned after the operation.
	 */
	public static boolean toggle(List<String> items, String identifier, int maximumSize) {
		if (items == null || identifier == null || identifier.isBlank()) {
			return false;
		}
		String normalized = identifier.trim();
		boolean wasPinned = items.removeIf(item -> item != null && item.trim().equals(normalized));
		if (wasPinned) {
			return false;
		}
		items.add(0, normalized);
		while (items.size() > Math.max(0, maximumSize)) {
			items.remove(items.size() - 1);
		}
		return true;
	}
}
