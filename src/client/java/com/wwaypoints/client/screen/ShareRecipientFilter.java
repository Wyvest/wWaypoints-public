package com.wwaypoints.client.screen;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Restricts verified suggestions without losing recipients explicitly selected by the user. */
enum ShareRecipientFilter {
	ALL("All", "No wWaypoints users available. Enter a username above."),
	FRIENDS("Friends", "No online friends using wWaypoints are available."),
	LOBBY("This lobby", "No wWaypoints users in this lobby are available.");

	private final String label;
	private final String emptyMessage;

	ShareRecipientFilter(String label, String emptyMessage) {
		this.label = label;
		this.emptyMessage = emptyMessage;
	}

	String label() { return label; }
	String emptyMessage() { return emptyMessage; }

	List<String> apply(List<String> candidates, List<String> selected, Set<String> friends, Set<String> lobby) {
		if (this == ALL) return candidates;
		Set<String> retained = selected.stream().map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
		Set<String> allowed = this == FRIENDS ? friends : lobby;
		return candidates.stream().filter(name -> {
			String key = name.toLowerCase(Locale.ROOT);
			return retained.contains(key) || allowed.contains(key);
		}).toList();
	}
}
