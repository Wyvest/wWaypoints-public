package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Holds the operator messages this player has not dismissed.
 *
 * Nothing here ever asks for a message. The backend sends each one down the
 * event stream in full, title and body included, so there is no round trip
 * between being told a message exists and being able to show it. The only
 * request this makes is the acknowledgement, which is a write and cannot be
 * anything else.
 *
 * Showing the popup is somebody else's job. This only decides what is waiting,
 * so it can be driven from the menu without owning the UI.
 */
public final class ClientMessageService {
	// Declared before INSTANCE on purpose. Static initialisers run in source
	// order, so a singleton declared above this would be constructed while the
	// URI was still null and every request would fail with a NullPointerException
	// before reaching the network.
	private static final URI CLIENT_API = SharingBackend.endpoint("/api/v2/client/");
	private static final ClientMessageService INSTANCE = new ClientMessageService();

	/** A client shows one popup at a time; a longer backlog is not worth holding. */
	private static final int MAX_WAITING = 5;

	private final SharingHttpTransport transport = SharingHttpTransport.production(CLIENT_API);
	private final Deque<ClientMessage> waiting = new ArrayDeque<>();
	/** Dismissed this session, so a slow acknowledgement cannot show it twice. */
	private final Set<String> dismissed = new LinkedHashSet<>();
	/**
	 * Closed without being answered, so it is not offered again this session.
	 *
	 * Unlike {@link #dismissed} this is never sent to the backend, so the message
	 * is still outstanding and returns on the next launch. That is the point:
	 * closing a popup is not an acknowledgement, but it does mean the player has
	 * seen it and does not want it right now.
	 */
	private final Set<String> deferred = new LinkedHashSet<>();
	private String account = "";

	private ClientMessageService() { }

	public static ClientMessageService get() { return INSTANCE; }

	/**
	 * Accept a message the backend pushed down the event stream.
	 *
	 * Duplicates are ignored rather than queued twice. The backend re-sends
	 * everything still outstanding whenever a socket opens, which is what makes a
	 * dropped frame repair itself on the next reconnect without this client
	 * retrying anything.
	 */
	synchronized void deliver(ClientMessage message) {
		if (SharingAvailability.outdated()) { waiting.clear(); return; }
		if (message == null || !message.valid()
			|| dismissed.contains(message.id()) || deferred.contains(message.id())) return;
		for (ClientMessage existing : waiting) {
			if (existing.id().equals(message.id())) return;
		}
		if (waiting.size() >= MAX_WAITING) return;
		waiting.addLast(message);
		// One line per message received. Low enough volume to keep, and the only
		// way to answer "did this player actually get it" from a log.
		com.wwaypoints.WaypointsMod.LOGGER.info("wWaypoints received message {} ({})", message.id(), message.kind());
	}

	/**
	 * The account channel moved. Messages arrive on their own, so there is
	 * nothing to collect here; only the entitlement snapshot is re-read.
	 */
	public void request() {
		SharingAuthService.get().requestRevalidation();
	}

	synchronized void selectAccount(String token) {
		if (account.equals(token)) return;
		com.wwaypoints.WaypointsMod.LOGGER.info("wWaypoints message account changed, discarding {} waiting", waiting.size());
		account = token;
		waiting.clear();
		dismissed.clear();
		deferred.clear();
	}

	synchronized void reset() {
		account = "";
		waiting.clear();
		dismissed.clear();
		deferred.clear();
	}

	/** The message to show now, or null when there is nothing waiting. */
	public synchronized ClientMessage next() {
		if (SharingAvailability.outdated()) waiting.clear();
		return waiting.peekFirst();
	}

	/**
	 * The same for the menu prompt, which also waits until the session is known to belong to
	 * the player signed in now. Messages pushed before that stay queued; if the session turns
	 * out to be another player's, selectAccount discards them.
	 */
	public ClientMessage nextForPlayer() { return next(SharingAuthService.get()); }

	ClientMessage next(SharingAuthService auth) { return auth.verifiedSessionToken().isEmpty() ? null : next(); }

	public synchronized boolean hasWaiting() { return next() != null; }

	/**
	 * Record that the player dismissed a message.
	 *
	 * The local record is what stops the popup returning during this session; the
	 * backend call is what stops it returning on the next launch. The local part
	 * happens first and unconditionally, so a failed request cannot trap somebody
	 * behind a popup they already answered.
	 */
	public void acknowledge(ClientMessage message, String token) {
		if (SharingAvailability.outdated()) { synchronized (this) { waiting.clear(); } return; }
		if (message == null) return;
		synchronized (this) {
			dismissed.add(message.id());
			waiting.removeIf(item -> item.id().equals(message.id()));
			if (dismissed.size() > 64) dismissed.remove(dismissed.iterator().next());
			if (token == null || token.isBlank()) return;
		}
		JsonObject body = new JsonObject();
		body.addProperty("id", message.id());
		transport.request(token, "announcements/ack", "POST", body.toString())
			.exceptionally(ignored -> null);
	}

	/** Convenience for UI code that does not hold the session token. */
	public void acknowledge(ClientMessage message) {
		acknowledge(message, SharingAuthService.get().sessionToken());
	}

	/**
	 * Record that the popup closed without being answered.
	 *
	 * The message stays outstanding on the backend and returns on the next
	 * launch, but it stops being offered for the rest of this session. Without
	 * this, closing the popup left the message at the head of the queue and the
	 * prompt reopened it a second later, so Escape appeared to do nothing and the
	 * player had to keep pressing it. Holding a player in a popup they have
	 * already looked at is not a reasonable way to ask for an acknowledgement.
	 */
	public synchronized void defer(ClientMessage message) {
		if (message == null || dismissed.contains(message.id())) return;
		deferred.add(message.id());
		waiting.removeIf(item -> item.id().equals(message.id()));
		if (deferred.size() > 64) deferred.remove(deferred.iterator().next());
	}

	/**
	 * Keep the account socket alive in the menu, where the ordinary sharing tick
	 * does not run. Outside a world the socket is the entire delivery mechanism,
	 * because it is the thing the backend pushes to.
	 */
	public void tickMenuStream(Minecraft client) {
		WaypointSharingService.get().tickMenuStream(client);
		if (client == null || client.level != null) return;
		selectAccount(SharingAuthService.get().sessionToken());
	}
}
