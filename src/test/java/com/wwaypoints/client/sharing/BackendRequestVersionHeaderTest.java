package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Guards the release header on every backend request.
 *
 * The backend decides who it will keep serving by X-WWaypoints-Version, and a
 * request without one reads as pre-0.8.1, because 0.8.0 never sent it and that
 * absence is the only signal there is. SharingAuthService once omitted it on all
 * four of its endpoints, which meant a current client looked like 0.8.0 on
 * precisely the requests it needs in order to authenticate. Switching the legacy
 * clients off would have locked every 0.8.1 player out of signing in.
 *
 * If this test fails, do not delete it. Put the header back.
 */
class BackendRequestVersionHeaderTest {
	@Test void everyAuthenticationEndpointReportsTheRelease() {
		URI[] endpoints = SharingAuthService.authenticationEndpoints();
		assertEquals(4, endpoints.length, "an endpoint was added or removed without updating this guard");
		for (URI endpoint : endpoints) {
			var request = SharingAuthService.backendRequest(endpoint).GET().build();
			assertEquals("wWaypoints", request.headers().firstValue("X-WSmoothie-Client").orElseThrow(
				() -> new AssertionError(endpoint + " does not identify itself as the mod")));
			String reported = request.headers().firstValue("X-WWaypoints-Version").orElseThrow(
				() -> new AssertionError(endpoint + " does not report its release; the backend would read it as 0.8.0"));
			assertFalse(reported.isBlank(), endpoint + " reported a blank release");
			assertEquals(ClientReleaseVersion.current(), reported, endpoint + " reported the wrong release");
		}
	}
}
