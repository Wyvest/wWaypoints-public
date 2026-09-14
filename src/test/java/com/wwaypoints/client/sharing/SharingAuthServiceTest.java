package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import java.io.IOException;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharingAuthServiceTest {
	@Test void disconnectedPatreonCannotRetainPaidEntitlement() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		http.enqueue(CompletableFuture.completedFuture(response(200,
			session(true, "wSupporter+").replace("\"patreon_connected\":true", "\"patreon_connected\":false"))));
		service.refreshMembership(null);
		assertFalse(service.snapshot().paid());
		assertFalse(service.snapshot().patreonConnected());
	}

	@Test void signedInSessionsRefreshAfterBoundedCacheLifetime() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		service.ensureValidated(null);
		assertEquals(1, http.requests().size());
		var deadline = SharingAuthService.class.getDeclaredField("nextValidationAt");
		deadline.setAccessible(true);
		deadline.setLong(service, 0);
		http.enqueue(CompletableFuture.completedFuture(response(200, session(false, ""))));
		service.ensureValidated(null);
		assertEquals(2, http.requests().size());
	}

	@Test void backgroundRefreshFailurePreservesMinecraftSessionButDropsPaidAccessAndRetries() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		http.enqueue(CompletableFuture.completedFuture(response(200, session(true, "wSupporter+"))));
		service.refreshMembership(null);
		assertTrue(service.snapshot().paid());
		var deadline = SharingAuthService.class.getDeclaredField("nextValidationAt");
		deadline.setAccessible(true);
		deadline.setLong(service, 0);
		http.enqueue(CompletableFuture.completedFuture(response(503, "{}")));
		service.ensureValidated(null);
		assertEquals(SharingAuthService.Status.SIGNED_IN, service.snapshot().status());
		assertEquals(TOKEN, service.sessionToken());
		assertTrue(service.snapshot().patreonConnected());
		assertFalse(service.snapshot().paid());
		service.ensureValidated(null);
		assertEquals(3, http.requests().size(), "Failed refresh backs off instead of retrying every tick");
		deadline.setLong(service, 0);
		http.enqueue(CompletableFuture.completedFuture(response(200, session(true, "wSupporter+"))));
		service.ensureValidated(null);
		assertTrue(service.snapshot().paid());
		assertEquals(TOKEN, service.sessionToken());
	}

	private static final String TOKEN = "0123456789abcdef0123456789abcdef";
	private static final String STATUS_PATH = "/api/v1/auth/session";

	@TempDir
	Path tempDir;

	@Test
	void signedInRefreshRequestsStatusAndPreservesSnapshotWhilePending() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		SharingAuthService.Snapshot before = service.snapshot();
		CompletableFuture<HttpResponse<String>> refresh = new CompletableFuture<>();
		http.enqueue(refresh);

		assertTrue(service.refreshMembership(() -> { }));

		assertEquals(2, http.requests().size());
		HttpRequest request = http.requests().get(1);
		assertEquals("GET", request.method());
		assertEquals(STATUS_PATH, request.uri().getPath());
		assertEquals("Bearer " + TOKEN, request.headers().firstValue("Authorization").orElseThrow());
		assertSame(before, service.snapshot());
		assertEquals(SharingAuthService.Status.SIGNED_IN, service.snapshot().status());

		refresh.complete(response(200, session(true, "wSupporter+")));
		assertTrue(service.snapshot().paid());
		assertEquals("wSupporter+", service.snapshot().membershipTier());
	}

	@Test
	void refreshCoalescesWhileValidationIsInFlight() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		http.enqueue(new CompletableFuture<>());

		assertTrue(service.refreshMembership(() -> { }));
		assertFalse(service.refreshMembership(() -> { }));
		assertEquals(2, http.requests().size());
	}

	@Test
	void refreshUsesRestoringFailureHandling() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		http.enqueue(CompletableFuture.completedFuture(response(500, "{}")));

		assertTrue(service.refreshMembership(() -> { }));

		assertEquals(2, http.requests().size());
		assertEquals(SharingAuthService.Status.ERROR, service.snapshot().status());
		assertEquals("Could not check sharing access right now. Try again.", service.snapshot().message());
	}

	@Test
	void refreshWithoutCachedTokenStartsMinecraftReauthentication() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = new SharingAuthService(http, new PatreonAuthStore(tempDir.resolve("missing.json")));

		assertTrue(service.refreshMembership(() -> { }));

		assertTrue(http.requests().isEmpty());
		assertEquals("", service.sessionToken());
		assertEquals(SharingAuthService.Status.ERROR, service.snapshot().status());
		assertEquals("Sign in to Minecraft, then try sharing again.", service.snapshot().message());
	}

	private SharingAuthService signedInService(RecordingHttpClient http) {
		PatreonAuthStore store = new PatreonAuthStore(tempDir.resolve("auth.json"));
		assertTrue(store.saveToken(TOKEN));
		http.enqueue(CompletableFuture.completedFuture(response(200, session(false, ""))));
		SharingAuthService service = new SharingAuthService(http, store);
		service.ensureValidated(null);
		assertEquals(SharingAuthService.Status.SIGNED_IN, service.snapshot().status());
		return service;
	}

	private static String session(boolean paid, String tier) {
		return """
			{"authenticated":true,"minecraft_verified":true,"paid":%s,"patreon_connected":true,
			 "membership_tier":"%s","display_name":"Patron","minecraft_username":""}
			""".formatted(paid, tier);
	}

	private static HttpResponse<String> response(int status, String body) {
		return new StringResponse(status, body);
	}

	private static final class RecordingHttpClient extends HttpClient {
		private final ArrayDeque<CompletableFuture<HttpResponse<String>>> responses = new ArrayDeque<>();
		private final List<HttpRequest> requests = new ArrayList<>();

		void enqueue(CompletableFuture<HttpResponse<String>> response) {
			responses.add(response);
		}

		List<HttpRequest> requests() {
			return List.copyOf(requests);
		}

		@Override
		public <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> responseBodyHandler)
			throws IOException, InterruptedException {
			throw new UnsupportedOperationException();
		}

		@Override
		@SuppressWarnings("unchecked")
		public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request,
			HttpResponse.BodyHandler<T> responseBodyHandler) {
			requests.add(request);
			CompletableFuture<HttpResponse<String>> response = responses.remove();
			return (CompletableFuture<HttpResponse<T>>)(CompletableFuture<?>)response;
		}

		@Override
		public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request,
			HttpResponse.BodyHandler<T> responseBodyHandler, HttpResponse.PushPromiseHandler<T> pushPromiseHandler) {
			return sendAsync(request, responseBodyHandler);
		}

		@Override public Optional<CookieHandler> cookieHandler() { return Optional.empty(); }
		@Override public Optional<Duration> connectTimeout() { return Optional.empty(); }
		@Override public Redirect followRedirects() { return Redirect.NEVER; }
		@Override public Optional<ProxySelector> proxy() { return Optional.empty(); }
		@Override public SSLContext sslContext() { return null; }
		@Override public SSLParameters sslParameters() { return new SSLParameters(); }
		@Override public Optional<Authenticator> authenticator() { return Optional.empty(); }
		@Override public Version version() { return Version.HTTP_1_1; }
		@Override public Optional<Executor> executor() { return Optional.empty(); }
	}

	private record StringResponse(int statusCode, String body) implements HttpResponse<String> {
		@Override public HttpRequest request() { return null; }
		@Override public Optional<HttpResponse<String>> previousResponse() { return Optional.empty(); }
		@Override public HttpHeaders headers() { return HttpHeaders.of(Map.of(), (left, right) -> true); }
		@Override public Optional<SSLSession> sslSession() { return Optional.empty(); }
		@Override public URI uri() { return URI.create("https://backend.wsmoothie.com" + STATUS_PATH); }
		@Override public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
	}
}
