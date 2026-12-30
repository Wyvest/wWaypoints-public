package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.BeforeEach;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharingAuthServiceTest {
	// These tests drive the auth flows directly; the launch check has its own tests.
	@BeforeEach void launchCheckHasPassed() { SharingLaunchGate.SHARED.assumeSupported(); }

	@Test void anAuthenticationRefusalRetiresTheReleaseAndStopsFurtherRequests() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		try {
			http.enqueue(CompletableFuture.completedFuture(response(426, "{\"error\":\"client_outdated\"}")));
			service.refreshMembership(null);
			assertTrue(SharingAvailability.outdated());
			int calls = http.requests().size();
			service.requestRevalidation();
			service.ensureValidated(null);
			service.retryMinecraftAuthentication(null);
			assertEquals(calls, http.requests().size());
		} finally { SharingLaunchGate.SHARED.assumeSupported(); }
	}

	@Test void anOldAccountResponseCannotChangeStateAfterCutoff() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		var pending = new CompletableFuture<HttpResponse<String>>();
		http.enqueue(pending);
		service.refreshMembership(null);
		var previous = service.snapshot();
		try {
			SharingLaunchGate.SHARED.markDeprecated();
			pending.complete(response(200, session(true, "wSupporter+")));
			assertSame(previous, service.snapshot());
		} finally { SharingLaunchGate.SHARED.assumeSupported(); }
	}

	@Test void anAuthenticationServiceBlockDoesNotClaimAnUpdateExists() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		try {
			http.enqueue(CompletableFuture.completedFuture(response(426,
				"{\"blocked\":true,\"update_available\":false,\"reason\":\"service_unavailable\"}")));
			service.refreshMembership(null);
			assertTrue(SharingAvailability.blocked());
			assertFalse(SharingAvailability.updateAvailable());
		} finally { SharingLaunchGate.SHARED.assumeSupported(); }
	}

	@Test void disconnectedPatreonCannotRetainPaidEntitlement() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		http.enqueue(CompletableFuture.completedFuture(response(200,
			session(true, "wSupporter+").replace("\"patreon_connected\":true", "\"patreon_connected\":false"))));
		service.refreshMembership(null);
		assertFalse(service.snapshot().paid());
		assertFalse(service.snapshot().patreonConnected());
	}

	@Test void signedInSessionsOnlyRefreshWhenTheBackendSignalsAChange() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		for (int tick = 0; tick < 1_000; tick++) service.ensureValidated(null);
		assertEquals(1, http.requests().size());
		http.enqueue(CompletableFuture.completedFuture(response(200, session(false, ""))));
		service.requestRevalidation();
		service.ensureValidated(null);
		assertEquals(2, http.requests().size());
		for (int tick = 0; tick < 1_000; tick++) service.ensureValidated(null);
		assertEquals(2, http.requests().size());
	}

	@Test void backgroundRefreshFailurePreservesFreeSharingAndWaitsForAnotherEventOrAction() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		http.enqueue(CompletableFuture.completedFuture(response(200, session(true, "wSupporter+"))));
		service.refreshMembership(null);
		assertTrue(service.snapshot().paid());
		http.enqueue(CompletableFuture.completedFuture(response(503, "{}")));
		service.requestRevalidation();
		service.ensureValidated(null);
		assertEquals(SharingAuthService.Status.SIGNED_IN, service.snapshot().status());
		assertEquals(TOKEN, service.sessionToken());
		assertTrue(service.snapshot().patreonConnected());
		assertFalse(service.snapshot().paid());
		for (int tick = 0; tick < 1_000; tick++) service.ensureValidated(null);
		assertEquals(3, http.requests().size(), "A failed refresh does not schedule recurring retries");
		http.enqueue(CompletableFuture.completedFuture(response(200, session(true, "wSupporter+"))));
		service.requestRevalidation();
		service.ensureValidated(null);
		assertTrue(service.snapshot().paid());
		assertEquals(TOKEN, service.sessionToken());
	}

	@Test void signalsDuringAReadAreCoalescedWithoutBeingDropped() {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		CompletableFuture<HttpResponse<String>> refresh = new CompletableFuture<>();
		http.enqueue(refresh);
		service.requestRevalidation();
		service.ensureValidated(null);
		service.requestRevalidation();
		service.requestRevalidation();
		service.ensureValidated(null);
		assertEquals(2, http.requests().size());
		refresh.complete(response(200, session(false, "")));
		http.enqueue(CompletableFuture.completedFuture(response(200, session(true, "wSupporter+"))));
		service.ensureValidated(null);
		assertTrue(service.snapshot().paid());
		for (int tick = 0; tick < 1_000; tick++) service.ensureValidated(null);
		assertEquals(3, http.requests().size());
	}

	@Test void browserWaitSendsNoChecksUntilTheBackendSignalsCompletion() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		browserWait(service);
		var transition = SharingAuthService.class.getDeclaredField("patreonTransition");
		transition.setAccessible(true);
		for (Object value : transition.getType().getEnumConstants()) {
			if (((Enum<?>) value).name().equals("CONNECT")) transition.set(service, value);
		}
		for (int tick = 0; tick < 1_000; tick++) service.ensureValidated(null);
		assertEquals(1, http.requests().size());
		assertEquals(SharingAuthService.Status.WAITING, service.snapshot().status());
		http.enqueue(CompletableFuture.completedFuture(response(200,
			session(false, "").replace("\"patreon_connected\":true", "\"patreon_connected\":false"))));
		service.requestRevalidation();
		service.ensureValidated(null);
		assertEquals(SharingAuthService.Status.WAITING, service.snapshot().status());
		for (int tick = 0; tick < 1_000; tick++) service.ensureValidated(null);
		assertEquals(2, http.requests().size(), "An unrelated client signal does not restart browser polling");
		http.enqueue(CompletableFuture.completedFuture(response(200, session(true, "wSupporter+"))));
		service.requestRevalidation();
		service.ensureValidated(null);
		assertTrue(service.snapshot().paid());
		assertEquals(SharingAuthService.Status.SIGNED_IN, service.snapshot().status());
		assertEquals(0L, longField(service, "browserWaitUntil"));
		assertEquals(3, http.requests().size());
	}

	private static final String TOKEN = "0123456789abcdef0123456789abcdef";

	@Test void launchUsesCurrentOriginAndPrefersTheRelativeTicket() {
		RecordingHttpClient http = new RecordingHttpClient();
		List<URI> opened = new ArrayList<>();
		SharingAuthService service = signedInService(http, opened);
		String path = "/login?ticket=" + "a".repeat(43);
		http.enqueue(CompletableFuture.completedFuture(response(201,
			"{\"login_path\":\"" + path + "\",\"login_url\":\"https://backend.wsmoothie.com/login\"}")));
		service.startSignIn("", null);
		assertEquals(List.of(URI.create("https://api.wsmoothie.com" + path)), opened);
		assertEquals(SharingAuthService.Status.WAITING, service.snapshot().status());
		assertEquals(ClientReleaseVersion.current(), http.requests().get(1).headers().firstValue("X-WWaypoints-Version").orElseThrow());
	}

	@Test void oldBackendResponsesKeepTheirTicketOnTheCurrentOrigin() {
		RecordingHttpClient http = new RecordingHttpClient();
		List<URI> opened = new ArrayList<>();
		SharingAuthService service = signedInService(http, opened);
		String path = "/login?ticket=" + "b".repeat(43);
		http.enqueue(CompletableFuture.completedFuture(response(201,
			"{\"login_url\":\"https://backend.wsmoothie.com" + path + "\"}")));
		service.startSignIn("", null);
		assertEquals(List.of(URI.create("https://api.wsmoothie.com" + path)), opened);
		assertEquals(SharingAuthService.Status.WAITING, service.snapshot().status());
	}

	@Test void missingTicketDoesNotOpenTheBrowserOrPretendToWait() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		List<URI> opened = new ArrayList<>();
		SharingAuthService service = signedInService(http, opened);
		http.enqueue(CompletableFuture.completedFuture(response(201, "{\"login_url\":\"https://api.wsmoothie.com/login\"}")));
		service.startSignIn("", null);
		assertTrue(opened.isEmpty());
		assertEquals(SharingAuthService.Status.ERROR, service.snapshot().status());
		assertEquals(0L, longField(service, "browserWaitUntil"));
		assertEquals(TOKEN, service.sessionToken());
	}

	@Test void restartRequestsAFreshTicketAndInvalidatesThePreviousWait() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		List<URI> opened = new ArrayList<>();
		SharingAuthService service = signedInService(http, opened);
		for (String ticket : List.of("a".repeat(43), "b".repeat(43))) {
			http.enqueue(CompletableFuture.completedFuture(response(201,
				"{\"login_path\":\"/login?ticket=" + ticket + "\"}")));
		}
		service.startSignIn("", null);
		long generation = longField(service, "flowGeneration");
		long deadline = longField(service, "browserWaitUntil");
		service.restartBrowserConnection(null);
		assertEquals(2, opened.size());
		assertFalse(opened.get(0).equals(opened.get(1)));
		assertTrue(service.endExpiredBrowserWait(generation, deadline, null));
		assertEquals(SharingAuthService.Status.WAITING, service.snapshot().status());
		assertEquals(TOKEN, service.sessionToken());
		assertEquals(3, http.requests().size());
		for (int tick = 0; tick < 100; tick++) service.ensureValidated(null);
		assertEquals(3, http.requests().size(), "Restart must not introduce polling");
	}
	private static final String STATUS_PATH = "/api/v3/auth/session";

	@Test void unlinkUsesMinecraftSessionAndNeverRequiresABrowserLogin() {
		RecordingHttpClient http = new RecordingHttpClient();
		List<URI> opened = new ArrayList<>();
		SharingAuthService service = signedInService(http, opened);
		http.enqueue(CompletableFuture.completedFuture(response(200,
			session(false, "").replace("\"patreon_connected\":true", "\"patreon_connected\":false"))));
		service.unlinkPatreon(null);
		assertTrue(opened.isEmpty());
		assertEquals(2, http.requests().size());
		var request = http.requests().get(1);
		assertEquals("POST", request.method());
		assertEquals("/api/v3/oauth/patreon/unlink", request.uri().getPath());
		assertEquals("Bearer " + TOKEN, request.headers().firstValue("Authorization").orElseThrow());
		assertEquals(ClientReleaseVersion.current(), request.headers().firstValue("X-WWaypoints-Version").orElseThrow());
		assertEquals(SharingAuthService.Status.SIGNED_IN, service.snapshot().status());
		assertFalse(service.snapshot().patreonConnected());
		assertFalse(service.snapshot().paid());
		assertEquals(TOKEN, service.sessionToken());
	}

	@Test void failedUnlinkKeepsAccountAndDoesNotWaitForAnUnopenedBrowser() {
		RecordingHttpClient http = new RecordingHttpClient();
		List<URI> opened = new ArrayList<>();
		SharingAuthService service = signedInService(http, opened);
		http.enqueue(CompletableFuture.completedFuture(response(503, "{}")));
		service.unlinkPatreon(null);
		assertEquals(SharingAuthService.Status.ERROR, service.snapshot().status());
		assertTrue(service.snapshot().patreonConnected());
		assertEquals(TOKEN, service.sessionToken());
		assertTrue(opened.isEmpty());
	}

	@TempDir
	Path tempDir;

	@Test void browserWaitExpiresWithoutDroppingMinecraftSessionOrMembership() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		http.enqueue(CompletableFuture.completedFuture(response(200, session(true, "wWaypoint Sharing"))));
		service.refreshMembership(null);
		long generation = browserWait(service);
		long deadline = longField(service, "browserWaitUntil");
		assertTrue(deadline > System.currentTimeMillis() + 115_000L);
		assertFalse(service.endExpiredBrowserWait(generation, deadline - 1, null));
		assertEquals(SharingAuthService.Status.WAITING, service.snapshot().status());
		assertTrue(service.snapshot().message().contains("more seconds"));

		assertTrue(service.endExpiredBrowserWait(generation, deadline, null));
		assertEquals(SharingAuthService.Status.SIGNED_IN, service.snapshot().status());
		assertTrue(service.snapshot().paid());
		assertTrue(service.snapshot().patreonConnected());
		assertEquals(TOKEN, service.sessionToken());
		assertTrue(service.snapshot().message().startsWith("Browser check ended."));
		assertEquals(0L, longField(service, "browserWaitUntil"));
		assertTrue(service.endExpiredBrowserWait(generation, deadline, null), "Old callbacks are invalidated");
		for (int tick = 0; tick < 1_000; tick++) service.ensureValidated(null);
		assertEquals(2, http.requests().size(), "The local browser timeout performs no status request");
		http.enqueue(CompletableFuture.completedFuture(response(200, session(false, "Early Access"))));
		assertTrue(service.refreshMembership(null), "Explicit refresh works immediately after timeout");
		assertFalse(service.snapshot().paid());
	}

	@Test void lateBrowserResponseCannotOverwriteExpiredAccount() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		long generation = browserWait(service);
		service.endExpiredBrowserWait(generation, longField(service, "browserWaitUntil"), null);
		var before = service.snapshot();
		var handler = SharingAuthService.class.getDeclaredMethod("handleStatus", HttpResponse.class,
			Throwable.class, String.class, long.class, Runnable.class, boolean.class);
		handler.setAccessible(true);
		handler.invoke(service, response(200, session(true, "wWaypoint Sharing")), null, TOKEN, generation, null, false);
		assertSame(before, service.snapshot());
		assertEquals(1, http.requests().size());
	}

	@Test void completedBrowserWaitClearsDeadlineAndIgnoresOldTimeout() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		long generation = browserWait(service);
		long deadline = longField(service, "browserWaitUntil");
		var handler = SharingAuthService.class.getDeclaredMethod("handleStatus", HttpResponse.class,
			Throwable.class, String.class, long.class, Runnable.class, boolean.class);
		handler.setAccessible(true);
		handler.invoke(service, response(200, session(false, "Early Access")), null, TOKEN, generation, null, false);
		assertEquals(SharingAuthService.Status.SIGNED_IN, service.snapshot().status());
		assertEquals(0L, longField(service, "browserWaitUntil"));
		assertFalse(service.endExpiredBrowserWait(generation, deadline, null));
		assertTrue(service.snapshot().message().contains("Ineligible plan"));
	}

	@Test void rejectedSessionCannotBecomeSignedInWhenOldBrowserWaitExpires() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = signedInService(http);
		long generation = browserWait(service);
		long deadline = longField(service, "browserWaitUntil");
		var handler = SharingAuthService.class.getDeclaredMethod("handleStatus", HttpResponse.class,
			Throwable.class, String.class, long.class, Runnable.class, boolean.class);
		handler.setAccessible(true);
		handler.invoke(service, response(401, "{}"), null, TOKEN, generation, null, false);
		assertEquals("", service.sessionToken());
		assertEquals(SharingAuthService.Status.ERROR, service.snapshot().status());
		assertFalse(service.endExpiredBrowserWait(generation, deadline, null));
		assertEquals(SharingAuthService.Status.ERROR, service.snapshot().status());
	}

	private static long browserWait(SharingAuthService service) throws Exception {
		long generation = longField(service, "flowGeneration");
		var method = SharingAuthService.class.getDeclaredMethod("beginBrowserWait", long.class, Runnable.class);
		method.setAccessible(true);
		method.invoke(service, generation, null);
		return generation;
	}

	private static long longField(SharingAuthService service, String name) throws Exception {
		var field = SharingAuthService.class.getDeclaredField(name);
		field.setAccessible(true);
		return field.getLong(service);
	}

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
		assertEquals(ClientReleaseVersion.current(), request.headers().firstValue("X-WWaypoints-Version").orElseThrow());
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

	private static final SharingAuthService.LocalAccount ALEX = new SharingAuthService.LocalAccount("Alex", "id-alex");
	private static final SharingAuthService.LocalAccount STEVE = new SharingAuthService.LocalAccount("Steve", "id-steve");

	private SharingAuthService savedSessionService(RecordingHttpClient http,
		java.util.function.Supplier<SharingAuthService.LocalAccount> player) {
		PatreonAuthStore store = new PatreonAuthStore(tempDir.resolve("saved.json"));
		assertTrue(store.saveToken(TOKEN));
		return new SharingAuthService(http, store, uri -> { }, player);
	}

	private static HttpResponse<String> sessionOf(String username) {
		return response(200, session(false, "").replace("\"minecraft_username\":\"\"", "\"minecraft_username\":\"" + username + "\""));
	}

	@Test void messagesForThePreviousPlayerAreNeverShownToTheNextOne() {
		RecordingHttpClient http = new RecordingHttpClient();
		var check = new CompletableFuture<HttpResponse<String>>();
		http.enqueue(check);
		SharingAuthService service = savedSessionService(http, () -> STEVE);
		ClientMessageService messages = ClientMessageService.get();
		messages.reset();
		try {
			service.ensureValidated(null);
			messages.selectAccount(service.sessionToken());
			messages.deliver(new ClientMessage("b".repeat(32), ClientMessage.Kind.NORMAL, "For Alex", "Private"));
			assertEquals(TOKEN, service.sessionToken(), "The saved session stays available to the check itself");
			assertEquals("", service.verifiedSessionToken());
			assertTrue(messages.hasWaiting());
			assertNull(messages.next(service));
			check.complete(sessionOf("Alex"));
			assertEquals("", service.verifiedSessionToken());
			assertNull(messages.next(service));
			messages.selectAccount(service.sessionToken());
			assertFalse(messages.hasWaiting(), "The next player starts with an empty queue");
		} finally { messages.reset(); }
	}

	@Test void messagesPushedDuringTheCheckAppearOnceItSucceedsAndStayDuringRefreshes() {
		RecordingHttpClient http = new RecordingHttpClient();
		var check = new CompletableFuture<HttpResponse<String>>();
		http.enqueue(check);
		SharingAuthService service = savedSessionService(http, () -> ALEX);
		ClientMessageService messages = ClientMessageService.get();
		messages.reset();
		try {
			service.ensureValidated(null);
			messages.selectAccount(service.sessionToken());
			var message = new ClientMessage("c".repeat(32), ClientMessage.Kind.NORMAL, "Notice", "Text");
			messages.deliver(message);
			assertNull(messages.next(service));
			check.complete(sessionOf("Alex"));
			assertEquals(TOKEN, service.verifiedSessionToken());
			assertEquals(message, messages.next(service));
			http.enqueue(CompletableFuture.completedFuture(response(503, "{}")));
			service.requestRevalidation();
			service.ensureValidated(null);
			assertEquals(TOKEN, service.verifiedSessionToken(), "A failed refresh does not unverify the player");
			assertEquals(message, messages.next(service));
		} finally { messages.reset(); }
	}

	@Test void changingTheMinecraftAccountWhileRunningWithdrawsTheOldSessionAtOnce() {
		RecordingHttpClient http = new RecordingHttpClient();
		http.enqueue(CompletableFuture.completedFuture(sessionOf("Alex")));
		var player = new java.util.concurrent.atomic.AtomicReference<>(ALEX);
		SharingAuthService service = savedSessionService(http, player::get);
		service.ensureValidated(null);
		assertEquals(TOKEN, service.verifiedSessionToken());
		player.set(STEVE);
		assertEquals("", service.verifiedSessionToken());
	}

	@Test void aFailedFirstCheckIsRepeatedAFewTimesWithoutPolling() throws Exception {
		RecordingHttpClient http = new RecordingHttpClient();
		SharingAuthService service = savedSessionService(http, () -> ALEX);
		var retryAt = SharingAuthService.class.getDeclaredField("savedSessionRetryAt");
		retryAt.setAccessible(true);
		for (int attempt = 1; attempt <= 4; attempt++) {
			http.enqueue(CompletableFuture.completedFuture(response(503, "{}")));
			for (int tick = 0; tick < 100; tick++) service.ensureValidated(null);
			assertEquals(attempt, http.requests().size());
			assertEquals(SharingAuthService.Status.ERROR, service.snapshot().status());
			assertEquals(TOKEN, service.sessionToken(), "A failed check never signs the player out");
			if (attempt == 4) assertEquals(0L, retryAt.getLong(service), "Three repeats at most");
			else {
				assertTrue(retryAt.getLong(service) > System.currentTimeMillis() + 25_000L);
				retryAt.setLong(service, 1L);
			}
		}
		http.enqueue(CompletableFuture.completedFuture(sessionOf("Alex")));
		service.requestRevalidation();
		service.ensureValidated(null);
		assertEquals(TOKEN, service.verifiedSessionToken(), "An account event still repairs it");
		for (int tick = 0; tick < 100; tick++) service.ensureValidated(null);
		assertEquals(5, http.requests().size());
	}

	private SharingAuthService signedInService(RecordingHttpClient http) {
		return signedInService(http, new ArrayList<>());
	}

	private SharingAuthService signedInService(RecordingHttpClient http, List<URI> opened) {
		PatreonAuthStore store = new PatreonAuthStore(tempDir.resolve("auth.json"));
		assertTrue(store.saveToken(TOKEN));
		http.enqueue(CompletableFuture.completedFuture(response(200, session(false, ""))));
		SharingAuthService service = new SharingAuthService(http, store, opened::add);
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
		@Override public URI uri() { return URI.create("https://api.wsmoothie.com" + STATUS_PATH); }
		@Override public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
	}
}
