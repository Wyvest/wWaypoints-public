package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Answers "who can I share with here" for the recipient pickers.
 *
 * Split out of WaypointSharingService, which owns sharing state and lifecycle;
 * this owns only the read path a picker needs. Both the fresh and the cached
 * answer go through the same eligibility checks, so a picker cannot show a row
 * the authoritative path would refuse.
 */
final class SharingPlayerLookup {
	private final SharingAuthService auth;
	private final SharingPlayerDiscovery discovery;
	private final Function<Minecraft, SharingWorldContext> context;
	private final Predicate<String> localUsername;

	SharingPlayerLookup(
		SharingAuthService auth,
		SharingPlayerDiscovery discovery,
		Function<Minecraft, SharingWorldContext> context,
		Predicate<String> localUsername
	) {
		this.auth = auth;
		this.discovery = discovery;
		this.context = context;
		this.localUsername = localUsername;
	}

	/** A verified session in a resolved world, or null when neither is ready. */
	private SharingWorldContext ready(Minecraft client, String token) {
		if (token.isBlank() || auth.snapshot().status() != SharingAuthService.Status.SIGNED_IN) return null;
		return context.apply(client);
	}

	/**
	 * deliver receives either a success list or a failure message, and is
	 * responsible for marshalling onto the game thread.
	 */
	void load(
		boolean forceRefresh,
		boolean network,
		BiConsumer<List<WaypointSharingService.Player>, String> deliver,
		Function<Throwable, String> message
	) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		if (token.isBlank() || auth.snapshot().status() != SharingAuthService.Status.SIGNED_IN) {
			deliver.accept(null, "Minecraft account verification is required before sharing.");
			return;
		}
		SharingWorldContext resolved = context.apply(client);
		if (resolved == null) {
			deliver.accept(null, SharingContextResolver.unavailableMessage(client));
			return;
		}
		discovery.load(token, resolved, forceRefresh, network).whenComplete((players, error) ->
			deliver.accept(error == null ? suggestions(players, resolved) : null, error == null ? null : message.apply(error)));
	}

	/** Recent verified rows can stay visible while the picker fetches a fresh list. */
	List<WaypointSharingService.Player> recent(boolean network) {
		Minecraft client = Minecraft.getInstance();
		String token = auth.sessionToken();
		SharingWorldContext resolved = ready(client, token);
		if (resolved == null) return List.of();
		return suggestions(discovery.recent(token, resolved, network), resolved);
	}

	List<WaypointSharingService.Player> suggestions(List<SharingApiClient.Player> players, SharingWorldContext resolved) {
		players.forEach(player -> SharingPlayerIdentities.remember(player.username(), player.uuid()));
		return SharingPlayerSuggestions.merge(players, resolved.visiblePlayers(), localUsername::test);
	}

	void clear() {
		discovery.clear();
	}

	void invalidate() { discovery.invalidate(); }

	/** Warm discovery after the first presence acknowledgement for a location. */
	void warm(String token, SharingWorldContext resolved, Consumer<Throwable> onFailure) {
		discovery.load(token, resolved, false, false).exceptionally(error -> {
			if (onFailure != null) onFailure.accept(error);
			return List.of();
		});
	}
}
