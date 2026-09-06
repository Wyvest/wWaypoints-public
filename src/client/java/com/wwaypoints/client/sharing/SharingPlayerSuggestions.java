package com.wwaypoints.client.sharing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Lists only backend-verified sharing users; tab-list presence does not prove mod availability. */
final class SharingPlayerSuggestions {
	private SharingPlayerSuggestions() { }

	static List<WaypointSharingService.Player> merge(List<SharingApiClient.Player> verified,
		List<String> visible, Predicate<String> isSelf) {
		LinkedHashMap<String, WaypointSharingService.Player> result = new LinkedHashMap<>();
		Set<String> visibleSelfAliases = visible == null ? Set.of() : visible.stream()
			.filter(value -> value != null && value.regionMatches(true, 0, "self:", 0, 5))
			.map(value -> key(value.substring(5))).collect(Collectors.toSet());
		if (verified != null) {
			for (SharingApiClient.Player player : verified) {
				if (player == null || invalid(player.username()) || isSelf.test(player.username())
					|| visibleSelfAliases.contains(key(player.username()))) continue;
				result.put(key(player.username()), new WaypointSharingService.Player(
					player.username(), player.uuid(), player.paid(), player.canOneTimeShare()));
			}
		}
		ArrayList<WaypointSharingService.Player> sorted = new ArrayList<>(result.values());
		sorted.sort((left, right) -> String.CASE_INSENSITIVE_ORDER.compare(left.username(), right.username()));
		return List.copyOf(sorted);
	}

	private static boolean invalid(String username) {
		return username == null || !username.matches("[A-Za-z0-9_]{3,16}");
	}

	private static String key(String username) {
		return username.toLowerCase(Locale.ROOT);
	}
}
