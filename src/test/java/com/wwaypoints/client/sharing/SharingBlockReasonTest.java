package com.wwaypoints.client.sharing;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpHeaders;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.*;

class SharingBlockReasonTest {
	@AfterEach void restoreGate() { SharingLaunchGate.SHARED.assumeSupported(); }

	@Test void launchStatusDistinguishesAnUpdateFromAServiceBlock() {
		var unavailable = SharingLaunchGate.verdict(200, "", "{\"blocked\":true,\"deprecated\":true,\"update_available\":false,\"reason\":\"service_unavailable\"}");
		assertTrue(unavailable.deprecated());
		assertEquals(SharingBlockReason.SERVICE_UNAVAILABLE, unavailable.reason());
		assertEquals(SharingBlockReason.UPDATE_REQUIRED,
			SharingLaunchGate.verdict(200, "", "{\"blocked\":true,\"update_available\":true,\"reason\":\"update_required\"}").reason());
		assertEquals(SharingBlockReason.UPDATE_REQUIRED,
			SharingLaunchGate.verdict(200, "", "{\"deprecated\":true}").reason());
		assertEquals(SharingBlockReason.SERVICE_UNAVAILABLE,
			SharingLaunchGate.verdict(426, "", "{\"update_available\":false}").reason());
		assertFalse(SharingLaunchGate.verdict(200, "", "{\"blocked\":false,\"deprecated\":false,\"update_available\":false}").deprecated());
	}

	@Test void serviceBlockHasNoUpdateActionAndReasonRefinementNeverReopensIt() {
		SharingLaunchGate.SHARED.markBlocked(SharingBlockReason.SERVICE_UNAVAILABLE);
		assertTrue(SharingAvailability.blocked());
		assertFalse(SharingAvailability.updateAvailable());
		assertEquals("Sharing unavailable", SharingAvailability.title());
		assertFalse(SharingAvailability.hint().toLowerCase(java.util.Locale.ROOT).contains("update"));
		assertTrue(SharingAvailability.detail().contains("No update is available"));
		assertTrue(SharingAvailability.detail().contains("Restart Minecraft"));
		assertEquals("client_blocked", SharingLaunchGate.SHARED.closedError().errorCode());
		SharingLaunchGate.SHARED.markDeprecated();
		assertFalse(SharingAvailability.updateAvailable(), "a metadata-free latch must not overwrite the explicit reason");
		SharingLaunchGate.SHARED.markBlocked(SharingBlockReason.UPDATE_REQUIRED);
		assertTrue(SharingAvailability.updateAvailable());
		assertFalse(SharingLaunchGate.SHARED.open());
	}

	@Test void longRateLimitsAndOutagesRemainTransient() {
		List<SharingBlockReason> reasons = new ArrayList<>();
		var backoff = new SharingRetryBackoff(() -> 0L, () -> 0L, () -> 0.0,
			(java.util.function.Consumer<SharingBlockReason>) reasons::add);
		for (int status : new int[]{429, 503}) {
			var ticket = backoff.begin("account-" + status);
			var error = assertThrows(SharingApiClient.SharingApiException.class,
				() -> backoff.response(ticket, status, "86400"));
			assertFalse(SharingRetryBackoff.isDeprecated(error));
		}
		assertTrue(reasons.isEmpty());
	}

	@Test void http426BodyIsParsedBeforeTheGenericRetirementLatch() throws Exception {
		SharingLaunchGate.SHARED.assumeSupported();
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/sharing/party", exchange -> {
			byte[] body = "{\"blocked\":true,\"deprecated\":true,\"update_available\":false,\"reason\":\"service_unavailable\"}".getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(426, body.length);
			try (var output = exchange.getResponseBody()) { output.write(body); }
		});
		server.start();
		try {
			var transport = SharingHttpTransport.production(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/sharing/"));
			var error = assertThrows(CompletionException.class, () -> transport.request("block-reason-test", "party", "GET", null).join());
			assertTrue(SharingAvailability.blocked());
			assertFalse(SharingAvailability.updateAvailable());
			assertEquals(SharingAvailability.UNAVAILABLE_DETAIL, SharingFailureMessages.message(error));
		} finally { server.stop(0); }
	}

	@Test void websocketRefusalHeadersPreserveNoUpdateReasonWithoutABody() {
		assertEquals(SharingBlockReason.SERVICE_UNAVAILABLE, SharingBlockReason.fromResponse(new Refusal(Map.of(
			"X-WWaypoints-Block-Reason", List.of("service_unavailable"), "X-WWaypoints-Update-Available", List.of("false")))));
		assertEquals(SharingBlockReason.UPDATE_REQUIRED, SharingBlockReason.fromResponse(new Refusal(Map.of())));
		assertEquals(SharingBlockReason.SERVICE_UNAVAILABLE, SharingBlockReason.parse("service_unavailable"));
	}

	@Test void blockedSharingCannotReachLinkedNativePartyActionsOrWarpAvailability() throws Exception {
		SharingLaunchGate.SHARED.markBlocked(SharingBlockReason.SERVICE_UNAVAILABLE);
		assertTrue(PartySharingAvailability.reject(null));
		var availability = PartyWarpService.class.getDeclaredMethod("integrationAvailable");
		availability.setAccessible(true);
		assertEquals(false, availability.invoke(null));
	}

	@Test void presetAndReceivePolicyErrorsKeepTheExplicitBlockExplanation() {
		var error = new SharingApiClient.SharingApiException(426, "client_blocked", 86_400_000L);
		assertEquals(SharingAvailability.UNAVAILABLE_DETAIL, SharingReceivePolicyService.errorMessage(error));
		assertEquals(SharingAvailability.UNAVAILABLE_DETAIL, PresetSharingService.errorMessage(error));
	}

	private record Refusal(Map<String, List<String>> values) implements HttpResponse<Void> {
		public int statusCode() { return 426; }
		public HttpHeaders headers() { return HttpHeaders.of(values, (a, b) -> true); }
		public Void body() { return null; }
		public java.net.http.HttpRequest request() { return null; }
		public java.util.Optional<HttpResponse<Void>> previousResponse() { return java.util.Optional.empty(); }
		public java.util.Optional<javax.net.ssl.SSLSession> sslSession() { return java.util.Optional.empty(); }
		public URI uri() { return URI.create("https://backend.example/api/v3/stream"); }
		public java.net.http.HttpClient.Version version() { return java.net.http.HttpClient.Version.HTTP_1_1; }
	}
}
