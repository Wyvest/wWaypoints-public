package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientActivityRequestTest {
	@Test void platformFieldsDistinguishLoadersAndRejectInvalidWireValues() {
		for (String loader : new String[]{"fabric", "quilt", "neoforge", "forge"}) {
			assertEquals("{\"minecraft_version\":\"26.2\",\"loader\":\"" + loader + "\"}",
				SharingHttpTransport.activityJson("token", "0.8.0", "26.2", loader, false));
		}
		for (String version : new String[]{"", "unknown", "1.21\"", "1.21\n"})
			assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityJson("token", "0.8.0", version, "fabric", false));
		assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityJson("token", "0.8.0", "1.21.11", "launcher", false));
	}
	@Test void requestUsesVerifiedIdentityReleaseAndRuntimePlatform() throws Exception {
		var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
		var received = new java.util.concurrent.atomic.AtomicReference<java.util.Map<String, String>>();
		server.createContext("/api/v3/client/activity", exchange -> {
			received.set(java.util.Map.of("method", exchange.getRequestMethod(),
				"body", new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8),
				"account", exchange.getRequestHeaders().getFirst("Authorization"),
				"client", exchange.getRequestHeaders().getFirst("X-WSmoothie-Client"),
				"version", exchange.getRequestHeaders().getFirst("X-WWaypoints-Version"),
				"type", exchange.getRequestHeaders().getFirst("Content-Type")));
			exchange.sendResponseHeaders(204, -1);
			exchange.close();
		});
		server.start();
		try {
			var transport = new SharingHttpTransport(java.net.URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/api/v3/sharing/"));
			assertEquals(204, transport.registerActivity("fixture-token", ClientReleaseVersion.current(), "1.21.11", "fabric", false).join());
			assertEquals(java.util.Map.of("method", "POST", "body", "{\"minecraft_version\":\"1.21.11\",\"loader\":\"fabric\"}",
				"account", "Bearer fixture-token", "client", "wWaypoints", "version", ClientReleaseVersion.current(), "type", "application/json"), received.get());
		} finally { server.stop(0); }
	}
	@Test void developmentLaunchMarksExistingActivityRequestWithoutAddingARequest() {
		assertEquals("{\"minecraft_version\":\"1.21.11\",\"loader\":\"fabric\",\"development\":true}",
			SharingHttpTransport.activityJson("fixture-token", "0.8.1", "1.21.11", "fabric", true));
	}
	@Test void releaseIsPackagedMetadataAndNotAnInventedFallback() {
		assertFalse(ClientReleaseVersion.current().isEmpty(), "processResources must generate the release version");
		assertEquals(ClientReleaseVersion.current(), ClientReleaseVersion.validated(ClientReleaseVersion.current()));
		for (String invalid : new String[]{"", "Unknown", "${version}", "0.8\r\nHeader:bad", "0.8 β", "1".repeat(49)})
			assertEquals("", ClientReleaseVersion.validated(invalid));
		assertEquals("1".repeat(48), ClientReleaseVersion.validated("1".repeat(48)));
		assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityJson("", "0.8.0", "1.21.11", "fabric", false));
		assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityJson("token", "unknown", "1.21.11", "fabric", false));
	}
}
