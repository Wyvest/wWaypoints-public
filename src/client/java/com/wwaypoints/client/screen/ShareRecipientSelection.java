package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Keeps exact recipients independent of the optional local player suggestions. */
final class ShareRecipientSelection {
	private final Map<String, String> selected = new LinkedHashMap<>();
	private List<String> available = List.of();

	void setAvailable(List<String> usernames) {
		available = usernames != null ? List.copyOf(usernames) : List.of();
	}

	boolean add(String username, boolean multiple) {
		String name = username != null ? username.strip() : "";
		if (!validUsername(name)) return false;
		if (!multiple) selected.clear();
		selected.putIfAbsent(key(name), name);
		return true;
	}

	void toggle(String username, boolean multiple) {
		if (contains(username)) selected.remove(key(username));
		else add(username, multiple);
	}

	boolean contains(String username) {
		return selected.containsKey(key(username));
	}

	List<String> selected() {
		return List.copyOf(selected.values());
	}

	void clear() {
		selected.clear();
	}

	void retain(List<String> usernames) {
		var keys = usernames.stream().map(ShareRecipientSelection::key).collect(java.util.stream.Collectors.toSet());
		selected.keySet().retainAll(keys);
	}

	List<String> candidates(String query) {
		Map<String, String> names = new LinkedHashMap<>(selected);
		for (String name : available) names.putIfAbsent(key(name), name);
		String filter = key(query != null ? query.strip() : "");
		List<String> matching = new ArrayList<>();
		for (var entry : names.entrySet()) {
			if (entry.getKey().contains(filter)) matching.add(entry.getValue());
		}
		return matching;
	}

	static boolean validUsername(String username) {
		return username != null && username.strip().matches("[A-Za-z0-9_]{1,16}");
	}

	private static String key(String username) {
		return username != null ? username.toLowerCase(Locale.ROOT) : "";
	}
}
