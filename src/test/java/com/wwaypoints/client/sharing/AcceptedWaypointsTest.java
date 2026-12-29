package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AcceptedWaypointsTest {
	private static final SharingWorldContext FIRST_JOIN = place("minecraft:overworld", "first");
	private static final SharingWorldContext SECOND_JOIN = place("minecraft:overworld", "second");
	private final AcceptedWaypoints accepted = new AcceptedWaypoints();
	private final WaypointSharingService.Invitation invitation = new WaypointSharingService.Invitation("delivery",
		WaypointSharingService.InvitationType.WAYPOINTS, WaypointSharingService.InvitationDirection.INCOMING, "Friend", "Player", "", "",
		"minecraft:overworld", 0L, new JsonObject());

	/** The server takes the waypoints out of the inbox once; a second accept finds nothing. */
	@Test void leavingBeforeTheAnswerArrivesAddsTheWaypointsAfterRejoining() throws Exception {
		var calls = new AtomicInteger();
		var received = new CountDownLatch(1);
		var left = new CountDownLatch(1);
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			exchange.getRequestBody().readAllBytes();
			boolean first = calls.incrementAndGet() == 1;
			if (first) {
				received.countDown();
				try { left.await(5, TimeUnit.SECONDS); } catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
			}
			exchange.sendResponseHeaders(first ? 204 : 404, -1);
			exchange.close();
		});
		server.start();
		try {
			var backoff = new SharingRetryBackoff(() -> 0, () -> 0, () -> 0);
			var api = new SharingApiClient(new SharingHttpTransport(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/"), backoff));
			accepted.sending("Player", FIRST_JOIN, invitation);
			var request = api.respondInvitation("session", "delivery", "waypoints", true).handle((ignored, error) -> error);
			assertTrue(received.await(5, TimeUnit.SECONDS));
			assertTrue(accepted.waitingAt("Player", FIRST_JOIN).isEmpty(), "Never sent twice while the first request runs");
			backoff.invalidateRequests();
			left.countDown();
			assertNotNull(accepted.answered("delivery", request.get(5, TimeUnit.SECONDS)));
			assertTrue(accepted.waiting("delivery"));

			assertEquals(List.of(invitation), accepted.waitingAt("player", SECOND_JOIN));
			accepted.sending("Player", SECOND_JOIN, invitation);
			var retry = api.respondInvitation("session", "delivery", "waypoints", true).handle((ignored, error) -> error);
			assertNull(accepted.answered("delivery", retry.get(5, TimeUnit.SECONDS)), "The waypoints can be added now");
		} finally { server.stop(0); }
	}

	@Test void onlyTheSameAccountInTheSamePlaceGetsThem() {
		accepted.sending("Player", FIRST_JOIN, invitation);
		accepted.answered("delivery", new java.util.concurrent.CancellationException());
		assertTrue(accepted.waitingAt("Other", SECOND_JOIN).isEmpty());
		assertTrue(accepted.waitingAt("Player", place("minecraft:the_nether", "second")).isEmpty());
		assertTrue(accepted.waitingAt("Player", new SharingWorldContext("elsewhere", "world", "minecraft:overworld", "x", List.of())).isEmpty());
		assertTrue(accepted.waitingAt("Player", null).isEmpty());
		assertEquals(1, accepted.waitingAt("Player", SECOND_JOIN).size());
	}

	@Test void anAnswerAfterSwitchingTheDimensionWaitsForTheRightOne() {
		accepted.sending("Player", FIRST_JOIN, invitation);
		assertNull(accepted.answered("delivery", null));
		assertFalse(accepted.belongsTo("delivery", place("minecraft:the_nether", "first")));
		assertTrue(accepted.belongsTo("delivery", FIRST_JOIN));
		assertEquals(List.of(invitation), accepted.waitingAt("Player", FIRST_JOIN), "Added when the player looks at that list again");
		accepted.forget("delivery");
		assertTrue(accepted.belongsTo("delivery", FIRST_JOIN));
	}

	@Test void aNormalAnswerIsHandledOnce() {
		accepted.sending("Player", FIRST_JOIN, invitation);
		assertNull(accepted.answered("delivery", null));
		accepted.forget("delivery");
		assertTrue(accepted.waitingAt("Player", SECOND_JOIN).isEmpty());
	}

	@Test void aRefusedOrCancelledInvitationIsNotAddedLater() {
		for (int status : new int[]{401, 404, 429}) {
			accepted.sending("Player", FIRST_JOIN, invitation);
			assertNotNull(accepted.answered("delivery", new SharingApiClient.SharingApiException(status, "refused")));
			assertFalse(accepted.waiting("delivery"));
		}
	}

	@Test void aFailedRetryStaysWaiting() {
		accepted.sending("Player", FIRST_JOIN, invitation);
		accepted.answered("delivery", new SharingApiClient.SharingApiException(503, "unavailable"));
		for (int status : new int[]{401, 429, 503}) {
			accepted.sending("Player", SECOND_JOIN, invitation);
			assertNotNull(accepted.answered("delivery", new SharingApiClient.SharingApiException(status, "later")));
			assertEquals(1, accepted.waitingAt("Player", SECOND_JOIN).size());
		}
		accepted.sending("Player", SECOND_JOIN, invitation);
		assertNull(accepted.answered("delivery", new SharingApiClient.SharingApiException(404, "invitation_not_found")));
		assertEquals(1, accepted.waitingAt("Player", SECOND_JOIN).size(), "Leaving again before they are added loses nothing");
		accepted.forget("delivery");
		assertFalse(accepted.waiting("delivery"));
	}

	private static SharingWorldContext place(String dimension, String join) {
		return new SharingWorldContext("server", "world", dimension, join, List.of());
	}
}
