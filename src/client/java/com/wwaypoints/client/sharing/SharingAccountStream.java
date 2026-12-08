package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;

/**
 * Owns the account-scoped event socket and decides what its signals mean.
 *
 * The connection is deliberately not tied to being in a world. The backend
 * needs a way to reach a client sitting in a menu, and holding one idle socket
 * is far cheaper than any periodic re-check would be. Keeping it here rather
 * than inside WaypointSharingService is what makes that possible: the sharing
 * service has nothing to do without a world, but the account still does.
 *
 * The account channel is handled here and never handed back to the caller.
 * Entitlement changes and waiting messages are not sharing resources and do not
 * need a world context, so routing them at the point they arrive keeps the
 * distinction in one place.
 */
final class SharingAccountStream {
	private final SharingLiveConnection live = new SharingLiveConnection();

	/** The nearby players from the pushed list, or empty when the request has to ask. */
	java.util.Optional<java.util.List<SharingApiClient.Player>> roster(String token) {
		return live.rosterPlayers(token);
	}

	/** Tells the backend which players to send a hint about; the list replaces the previous one. */
	void watch(String token, java.util.List<String> names) {
		live.watch(token, names);
	}

	/** Presence down the open socket, or null when REST has to carry it. */
	java.util.concurrent.CompletableFuture<Boolean> presence(String token, SharingWorldContext context) {
		return live.sendPresence(token, context);
	}
	private final SharingAuthService auth;

	SharingAccountStream(SharingAuthService auth) {
		this.auth = auth;
	}

	boolean connected() { return live.connected(); }

	/** What the backend last asked of this client; the defaults until it has said. */
	SharingStreamPace pace() { return live.pace(); }

	void reset() { live.reset(); }

	/**
	 * Tick the socket and return the sharing-resource bits for the caller to
	 * apply. The account channel is consumed here.
	 */
	int tick(String token) {
		live.tick(token);
		int refresh = route(live.takeRefresh());
		PresetInvitations.get().tick(token);
		return refresh;
	}

	/**
	 * Keep the socket alive outside a world.
	 *
	 * Sharing resources cannot be read without a world context, so their bits
	 * are returned for the next in-world sync to apply rather than dropped: a
	 * hint that arrives in the menu still matters once the player joins.
	 */
	int tickMenu(Minecraft client) {
		if (client == null || client.level != null) return 0;
		return tickAccount();
	}

	/**
	 * Keep the account socket alive where no sharing world context exists, in menus and in
	 * worlds sharing does not cover (singleplayer). Preset invitations and messages belong to
	 * the account, so they must still arrive there; world-resource bits wait for a valid context.
	 */
	int tickAccount() {
		String token = auth.sessionToken();
		if (token.isBlank()) {
			PresetInvitations.get().tick(token);
			live.reset();
			return 0;
		}
		return tick(token);
	}

	private int route(int refresh) {
        if ((refresh & SharingLiveConnection.INBOX) != 0) PresetSharingService.invalidate();
		if ((refresh & SharingLiveConnection.CLIENT) != 0) {
			auth.requestRevalidation();
			SharingOfferService.get().invalidate();
			ClientMessageService.get().request();
		}
		return refresh & ~SharingLiveConnection.CLIENT;
	}
}
