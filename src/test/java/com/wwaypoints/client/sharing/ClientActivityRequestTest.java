package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientActivityRequestTest {
	private static String body(java.net.http.HttpRequest request) {
		var response = java.net.http.HttpResponse.BodySubscribers.ofString(java.nio.charset.StandardCharsets.UTF_8);
		request.bodyPublisher().orElseThrow().subscribe(new java.util.concurrent.Flow.Subscriber<java.nio.ByteBuffer>() {
			public void onSubscribe(java.util.concurrent.Flow.Subscription subscription) { response.onSubscribe(subscription); }
			public void onNext(java.nio.ByteBuffer bytes) { response.onNext(java.util.List.of(bytes)); }
			public void onError(Throwable error) { response.onError(error); }
			public void onComplete() { response.onComplete(); }
		});
		return response.getBody().toCompletableFuture().join();
	}
	@Test void platformFieldsDistinguishLoadersAndRejectInvalidWireValues() {
		for (String loader : new String[]{"fabric", "quilt", "neoforge", "forge"}) {
			assertEquals("{\"minecraft_version\":\"26.2\",\"loader\":\"" + loader + "\"}",
				body(SharingHttpTransport.activityRequest("token", "0.8.0", "26.2", loader)));
		}
		for (String version : new String[]{"", "unknown", "1.21\"", "1.21\n"})
			assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityRequest("token", "0.8.0", version, "fabric"));
		assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityRequest("token", "0.8.0", "1.21.11", "launcher"));
	}
	@Test void requestUsesVerifiedIdentityReleaseAndRuntimePlatform() {
		var request = SharingHttpTransport.activityRequest("fixture-token", "0.8.0-alpha", "1.21.11", "fabric");
		assertEquals("https://backend.wsmoothie.com/api/v1/client/activity", request.uri().toString());
		assertEquals("POST", request.method());
		assertEquals("{\"minecraft_version\":\"1.21.11\",\"loader\":\"fabric\"}", body(request));
		assertEquals("Bearer fixture-token", request.headers().firstValue("Authorization").orElseThrow());
		assertEquals("wWaypoints", request.headers().firstValue("X-WSmoothie-Client").orElseThrow());
		assertEquals("0.8.0-alpha", request.headers().firstValue("X-WWaypoints-Version").orElseThrow());
		assertEquals("application/json", request.headers().firstValue("Content-Type").orElseThrow());
	}
	@Test void developmentLaunchMarksExistingActivityRequestWithoutAddingARequest() {
		var request = SharingHttpTransport.activityRequest("fixture-token", "0.8.1", "1.21.11", "fabric", true);
		assertEquals("{\"minecraft_version\":\"1.21.11\",\"loader\":\"fabric\",\"development\":true}", body(request));
	}
	@Test void releaseIsPackagedMetadataAndNotAnInventedFallback() {
		assertFalse(ClientReleaseVersion.current().isEmpty(), "processResources must generate the release version");
		assertEquals(ClientReleaseVersion.current(), ClientReleaseVersion.validated(ClientReleaseVersion.current()));
		for (String invalid : new String[]{"", "Unknown", "${version}", "0.8\r\nHeader:bad", "0.8 β", "1".repeat(49)})
			assertEquals("", ClientReleaseVersion.validated(invalid));
		assertEquals("1".repeat(48), ClientReleaseVersion.validated("1".repeat(48)));
		assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityRequest("", "0.8.0", "1.21.11", "fabric"));
		assertThrows(IllegalArgumentException.class, () -> SharingHttpTransport.activityRequest("token", "unknown", "1.21.11", "fabric"));
	}
}
