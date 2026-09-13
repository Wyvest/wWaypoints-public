package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharingReceivePolicyTest {
	private final SharingReceivePolicy.Player player = new SharingReceivePolicy.Player(
		"550E8400-E29B-41D4-A716-446655440000", "TestPlayer");

	@Test void renamedAndDifferentlyFormattedIdentitiesCannotBeAddedTwice() {
		var policy = new SharingReceivePolicy("blacklist", List.of()).add(player);
		assertSame(policy, policy.add(new SharingReceivePolicy.Player(player.uuid(), "RenamedPlayer")));
		assertTrue(policy.remove(new SharingReceivePolicy.Player(player.uuid(), "RenamedPlayer")).players().isEmpty());
	}

	@Test void switchingModesRetainsTheListAndRoundTripsThroughBackendJson() {
		var original = new SharingReceivePolicy("blacklist", List.of(player));
		var whitelist = original.withMode(true);
		assertTrue(whitelist.whitelist());
		assertEquals(original.players(), whitelist.players());
		Gson gson = new Gson();
		assertEquals(whitelist, gson.fromJson(gson.toJson(whitelist), SharingReceivePolicy.class));
		assertFalse(original.whitelist());
	}

	@Test void emptyBackendArrayAndInvalidModeAreHandledExplicitly() {
		assertTrue(new SharingReceivePolicy("blacklist", null).players().isEmpty());
		assertThrows(IllegalArgumentException.class, () -> new SharingReceivePolicy("unknown", List.of()));
		assertThrows(IllegalArgumentException.class, () -> new SharingReceivePolicy.Player("", "TestPlayer"));
	}

	@Test void accountListHasAnExplicitLimit() {
		SharingReceivePolicy policy = new SharingReceivePolicy("whitelist", List.of());
		for (int i = 0; i < SharingReceivePolicy.MAX_PLAYERS; i++) {
			policy = policy.add(new SharingReceivePolicy.Player(String.format("%032x", i), "Player" + i));
		}
		SharingReceivePolicy full = policy;
		assertThrows(IllegalArgumentException.class, () -> full.add(player));
	}
}
