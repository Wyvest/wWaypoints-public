package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Fetches operator messages and holds the ones this player has not dismissed.
 *
 * Deliberately not on a timer. A message is read once when the account is first
 * verified in a session, and again only when the event stream reports the
 * account channel moved. That is what lets 0.8.1 stop polling the way 0.8.0
 * does; adding a poll here would give back the traffic the stream just saved.
 *
 * Showing the popup is somebody else's job. This service only decides what is
 * waiting, so it can be driven from both the title screen and an in-world tick
 * without either one owning the state.
 */
public final class ClientMessageService {
	// Declared before INSTANCE on purpose. Static initialisers run in source
	// order, so a singleton declared above this would be constructed while the
	// URI was still null and every request would fail with a NullPointerException
	// before reaching the network.
	private static final URI CLIENT_API = SharingBackend.endpoint("/api/v2/client/");
	private static final ClientMessageService INSTANCE = new ClientMessageService();

	// The shared transport already reports the release version on every request,
	// which is what lets the backend target a message at one build.
	private final SharingHttpTransport transport = new SharingHttpTransport(CLIENT_API);
	private final Deque<ClientMessage> waiting = new ArrayDeque<>();
	/** Dismissed this session, so a slow acknowledgement cannot show it twice. */
	private final Set<String> dismissed = new LinkedHashSet<>();
	private String account = "";
	private boolean fetching;
	private boolean requested;
	private CompletableFuture<?> pending;

	private ClientMessageService() { }

	public static ClientMessageService get() { return INSTANCE; }

	/** Ask for a fresh read at the next opportunity. */
	public synchronized void request() { requested = true; }

	synchronized void selectAccount(String token) {
		if (account.equals(token)) return;
		account = token;
		waiting.clear();
		dismissed.clear();
		requested = !token.isBlank();
		fetching = false;
		if (pending != null) pending.cancel(true);
		pending = null;
	}

	synchronized void reset() {
		account = "";
		waiting.clear();
		dismissed.clear();
		requested = false;
		fetching = false;
		if (pending != null) pending.cancel(true);
		pending = null;
	}

	/**
	 * Perform a read if one was asked for. Safe to call from any tick; it does
	 * nothing unless something actually requested a refresh.
	 */
	synchronized void tick(String token) {
		if (token.isBlank()) return;
		if (!account.equals(token)) selectAccount(token);
		if (!requested || fetching) return;
		requested = false;
		fetching = true;
		pending = transport.request(token, "session", "GET", null).whenComplete((response, error) -> {
			List<ClientMessage> messages = List.of();
			if (error == null && response != null && response.statusCode() == 200) {
				try {
					JsonObject payload = JsonParser.parseString(response.body()).getAsJsonObject();
					messages = ClientMessage.parse(payload);
				} catch (RuntimeException ignored) {
					// A malformed response is not worth interrupting anybody over.
				}
			}
			accept(messages, error != null);
		});
	}

	private synchronized void accept(List<ClientMessage> messages, boolean failed) {
		fetching = false;
		pending = null;
		// A failed read is retried the next time something asks, rather than on a
		// timer of its own. There is no urgency: the message is still waiting.
		if (failed) return;
		waiting.clear();
		for (ClientMessage message : messages) {
			if (!dismissed.contains(message.id())) waiting.addLast(message);
		}
	}

	/** The message to show now, or null when there is nothing waiting. */
	public synchronized ClientMessage next() { return waiting.peekFirst(); }

	public synchronized boolean hasWaiting() { return !waiting.isEmpty(); }

	/**
	 * Record that the player dismissed a message.
	 *
	 * The local record is what stops the popup returning during this session; the
	 * backend call is what stops it returning on the next launch. The local part
	 * happens first and unconditionally, so a failed request cannot trap somebody
	 * behind a popup they already answered.
	 */
	public void acknowledge(ClientMessage message, String token) {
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
	 * Drive the service from the title screen, where there is no world and the
	 * ordinary sharing tick does not run. This is what makes a message appear on
	 * launch, and again when somebody who is already playing disconnects back to
	 * the menu.
	 */
	/**
	 * Drive the service from the menu, where the ordinary sharing tick does not
	 * run.
	 *
	 * There is no timer here on purpose. The event stream is kept connected in
	 * the menu too, so the backend tells this client when a message is waiting
	 * and it reads exactly once in response. A periodic re-check would be
	 * polling, which is the cost this whole design exists to remove.
	 */
	public void tickMenuStream(Minecraft client) {
		WaypointSharingService.get().tickMenuStream(client);
		menuTick(client);
	}

	public void menuTick(Minecraft client) {
		if (client == null || client.level != null) return;
		// The stored session token is enough here. Requiring a completed
		// validation would mean authenticating from the title screen, which this
		// mod has never done and which is not worth starting for a popup. A
		// token that has since expired simply returns nothing.
		String token = SharingAuthService.get().sessionToken();
		if (token.isBlank()) return;
		tick(token);
	}
}
