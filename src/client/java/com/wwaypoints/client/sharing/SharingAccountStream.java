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
	private final SharingLiveConnection live;
	private boolean blocked;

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
		this(auth, new SharingLiveConnection());
	}

	SharingAccountStream(SharingAuthService auth, SharingLiveConnection live) {
		this.auth = auth;
		this.live = live;
	}

	boolean connected() { return live.connected(); }

	/** A missed invitation can expire before the next handshake. Use the normal paced
	 * read path once on demand, leaving an outstanding retry or local edit alone. */
	void refreshOnListOpen(PushRefreshSchedule reads, boolean pendingEdit) {
		if (blocked || connected() || reads.requested()) return;
		reads.request(SharingLiveConnection.INBOX | (pendingEdit ? 0 : SharingLiveConnection.FOLDERS));
	}

	/** Whether this account's current backend promises guarded withdrawals. */
	boolean disconnectWithdraws(String token) { return live.disconnectWithdraws(token); }

	/** Whether presence is carried by the socket; otherwise it goes over HTTP. */
	boolean carriesPresence() { return live.carriesPresence(); }

	/** What the backend last asked of this client; the defaults until it has said. */
	SharingStreamPace pace() { return live.pace(); }

	/**
	 * Forgets the account: only for sign-out or a different account. tick() already
	 * does this itself whenever the token changes.
	 */
	void reset() { live.reset(); }

	/** A world was joined or left. The socket stays up; see SharingLiveConnection#worldChanged. */
	void worldChanged() { live.worldChanged(); }

	/** The player left a place: closes the socket unless its backend can withdraw them without that. */
	void leaveWorld() { live.leaveWorld(); }

	/**
	 * The server forbids the mod: the socket closes until unblock(). Enforcement repeats
	 * every tick, so only the call that changes something returns true.
	 */
	boolean block() {
		if (blocked) return false;
		blocked = true;
		live.suspendAndForget();
		return true;
	}

	void unblock() { blocked = false; }

	/** The launch gate is closed: close without forgetting backoff, budget or pace. */
	void suspend() { live.suspend(); }

	/**
	 * Tick the socket and return the sharing-resource bits for the caller to
	 * apply. The account channel is consumed here.
	 */
	int tick(String token) {
		if (blocked) return 0;
		live.tick(token);
		int refresh = route(live.takeRefresh());
		PresetInvitations.get().tick(auth.verifiedSessionToken());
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
			// Signed out: the token change resets the socket once, not on every tick.
			live.tick(token);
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
