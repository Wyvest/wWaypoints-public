package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientActivityRequestTest {
	@Test void requestUsesOnlyExistingIdentityAndReleaseHeaderWithNoBody() {
		var request = SharingHttpTransport.activityRequest("fixture-token", "0.8.0-alpha");
		assertEquals("https://backend.wsmoothie.com/api/v1/client/activity", request.uri().toString());
		assertEquals("POST", request.method());
		assertEquals(0, request.bodyPublisher().orElseThrow().contentLength());
		assertEquals("Bearer fixture-token", request.headers().firstValue("Authorization").orElseThrow());
		assertEquals("wWaypoints", request.headers().firstValue("X-WSmoothie-Client").orElseThrow());
		assertEquals("0.8.0-alpha", request.headers().firstValue("X-WWaypoints-Version").orElseThrow());
		assertEquals(3, request.headers().map().size());
	}
	@Test void releaseIsPackagedMetadataAndNotAnInventedFallback() {
		assertFalse(ClientReleaseVersion.current().isEmpty(), "processResources must generate the release version");
		assertEquals(ClientReleaseVersion.current(), ClientReleaseVersion.validated(ClientReleaseVersion.current()));
		for (String invalid : new String[]{"", "Unknown", "${version}", "0.8\r\nHeader:bad", "0.8 β", "1".repeat(49)})
			assertEquals("", ClientReleaseVersion.validated(invalid));
		assertEquals("1".repeat(48), ClientReleaseVersion.validated("1".repeat(48)));
		assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityRequest("", "0.8.0"));
		assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityRequest("token", "unknown"));
	}
}
