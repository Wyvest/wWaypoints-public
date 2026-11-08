package com.wwaypoints.client.sharing;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Account settings owned by the sharing backend, separate from portable visual presets. */
public record SharingReceivePolicy(String mode, List<Player> players) {
	public static final int MAX_PLAYERS = 100;

	public SharingReceivePolicy {
		if (!"blacklist".equals(mode) && !"whitelist".equals(mode)) {
			throw new IllegalArgumentException("Invalid receive mode");
		}
		players = List.copyOf(players == null ? List.of() : players);
	}

	public boolean whitelist() { return "whitelist".equals(mode); }

	public boolean allowsEveryone() { return !whitelist() && players.isEmpty(); }

	public SharingReceivePolicy withMode(boolean whitelist) {
		return new SharingReceivePolicy(whitelist ? "whitelist" : "blacklist", players);
	}

	public SharingReceivePolicy add(Player player) {
		if (players.stream().anyMatch(existing -> existing.uuid().equals(player.uuid()))) return this;
		if (players.size() >= MAX_PLAYERS) throw new IllegalArgumentException("The list is full (100 players).");
		List<Player> updated = new ArrayList<>(players);
		updated.add(player);
		return new SharingReceivePolicy(mode, updated);
	}

	public SharingReceivePolicy remove(Player player) {
		return new SharingReceivePolicy(mode, players.stream().filter(entry -> !entry.uuid().equals(player.uuid())).toList());
	}

	public record Player(String uuid, String username) {
		public Player {
			uuid = uuid == null ? "" : uuid.replace("-", "").toLowerCase(Locale.ROOT);
			if (!uuid.matches("[0-9a-f]{32}") || username == null || !username.matches("[A-Za-z0-9_]{3,16}")) {
				throw new IllegalArgumentException("Invalid Minecraft player");
			}
		}
	}
}
