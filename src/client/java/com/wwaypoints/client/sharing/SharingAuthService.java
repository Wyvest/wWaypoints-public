package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class SharingAuthService {
	private static final URI MINECRAFT_CHALLENGE_URI = SharingBackend.endpoint("/api/v1/auth/minecraft/challenge");
	private static final URI MINECRAFT_COMPLETE_URI = SharingBackend.endpoint("/api/v1/auth/minecraft/complete");
	private static final URI MINECRAFT_JOIN_URI = URI.create("https://sessionserver.mojang.com/session/minecraft/join");
	private static final URI PATREON_LAUNCH_URI = SharingBackend.endpoint("/api/v1/oauth/patreon/launch");
	private static final URI STATUS_URI = SharingBackend.endpoint("/api/v1/auth/session");
	private static final URI UNLINK_URI = SharingBackend.endpoint("/api/v1/oauth/patreon/unlink");
	private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(12);
	private static final long BROWSER_WAIT_MS = TimeUnit.MINUTES.toMillis(2);
	private static final int MAX_SAVED_SESSION_RETRIES = 3;
	private static final long SAVED_SESSION_RETRY_MS = 30_000L;
	private static final class InstanceHolder {
		private static final SharingAuthService INSTANCE = new SharingAuthService(
			HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build(),
			new PatreonAuthStore()
		);
	}

	private final HttpClient httpClient;
	private final PatreonAuthStore authStore;
	private final java.util.function.Consumer<URI> browserOpener;
	private final Gson gson = new Gson();
	private volatile Snapshot snapshot;
	private volatile String verifiedActivityAccount = "";
	private volatile String sessionToken;
	private volatile long flowGeneration;
	private volatile boolean validationStarted;
	private volatile boolean backgroundValidation;
	private volatile boolean validationRequested = true;
	private String observedMinecraftUsername = "";
	private volatile PatreonTransition patreonTransition = PatreonTransition.NONE;
	private volatile long browserWaitUntil;
	private final java.util.function.Supplier<LocalAccount> localAccount;
	/** Checks of a saved session that failed before it was ever verified, and when to try the next. */
	private int savedSessionFailures;
	private long savedSessionRetryAt;

	/** The player signed in to Minecraft now, who may differ from the one a saved session belongs to. */
	record LocalAccount(String username, String profileId) { }

	SharingAuthService(HttpClient httpClient, PatreonAuthStore authStore) {
		this(httpClient, authStore, uri -> Util.getPlatform().openUri(uri));
	}

	SharingAuthService(HttpClient httpClient, PatreonAuthStore authStore, java.util.function.Consumer<URI> browserOpener) {
		this(httpClient, authStore, browserOpener, SharingAuthService::minecraftAccount);
	}

	SharingAuthService(HttpClient httpClient, PatreonAuthStore authStore, java.util.function.Consumer<URI> browserOpener,
		java.util.function.Supplier<LocalAccount> localAccount) {
		this.localAccount = Objects.requireNonNull(localAccount);
		this.httpClient = Objects.requireNonNull(httpClient);
		this.authStore = Objects.requireNonNull(authStore);
		this.browserOpener = Objects.requireNonNull(browserOpener);
		// A development launch may carry a ready-made session token (see SharingDevMode); real
		// builds never do, so this falls through to the stored token and the normal sign-in.
		String devSession = SharingDevMode.sessionToken();
		this.sessionToken = !devSession.isEmpty() ? devSession : authStore.loadToken();
		this.snapshot = new Snapshot(Status.CHECKING, false, false, "", "", "", "Preparing free sharing…");
	}

	public static SharingAuthService get() {
		return InstanceHolder.INSTANCE;
	}

	public Snapshot snapshot() {
		return snapshot;
	}

	/** A stuck browser handoff needs a fresh ticket, not another visit to the same broken page. */
	public synchronized void restartBrowserConnection(Runnable onChanged) {
		if (snapshot.status() != Status.WAITING) return;
		if (patreonTransition == PatreonTransition.DISCONNECT) unlinkPatreon(onChanged);
		else startSignIn("", onChanged);
	}

	/** Opaque session for authenticated client services; never display or log it. */
	public String sessionToken() {
		return sessionToken;
	}

	String activityAccount() { return verifiedActivityAccount; }

	/**
	 * The session once the backend has confirmed that it belongs to the player signed in to
	 * Minecraft now, otherwise empty. A saved session may be another player's, so nothing that
	 * was sent to its owner may be shown before then. A refresh for the same player keeps it.
	 */
	public String verifiedSessionToken() {
		String token = sessionToken;
		String verified = verifiedActivityAccount;
		return !verified.isEmpty() && verified.equals(localAccount.get().profileId()) ? token : "";
	}

	/**
	 * Why a backend request cannot be made yet, or null when it can. Background
	 * work just waits for the launch check; something a person asked for says so.
	 */
	private static String gateMessage() {
		if (SharingLaunchGate.SHARED.open()) return null;
		return SharingLaunchGate.SHARED.deprecated() ? SharingAvailability.detail()
			: "Still checking the backend. Try again in a moment.";
	}

	public synchronized void ensureValidated(Runnable onChanged) {
		// Validation stays requested and runs on the first tick after the launch
		// check has cleared this release.
		if (!SharingLaunchGate.SHARED.open()) return;
		String localUsername = currentMinecraftUsername();
		if (!localUsername.isEmpty() && !localUsername.equalsIgnoreCase(observedMinecraftUsername)) {
			observedMinecraftUsername = localUsername;
			validationRequested = true;
		}
		if (savedSessionRetryAt != 0L && System.currentTimeMillis() >= savedSessionRetryAt) {
			savedSessionRetryAt = 0L;
			validationRequested = true;
		}
		if (validationStarted || !validationRequested) {
			return;
		}
		validationRequested = false;
		validationStarted = true;
		backgroundValidation = snapshot.status() == Status.SIGNED_IN || snapshot.status() == Status.WAITING;
		// Keep the browser's one-shot local timeout attached to its current flow.
		long generation = browserWaitUntil != 0L ? flowGeneration : ++flowGeneration;
		if (sessionToken.isEmpty()) {
			beginMinecraftAuthentication(generation, onChanged);
		} else {
			requestStatus(sessionToken, generation, onChanged, true);
		}
	}

	/**
	 * Check the account again at the next opportunity. Called when the event
	 * stream reports the account channel moved, which is how an entitlement
	 * change reaches a client that is no longer polling for one.
	 */
	public synchronized void requestRevalidation() {
		// Remember signals received during an in-flight read as well as during a browser wait.
		validationRequested = true;
	}

	public synchronized void retryMinecraftAuthentication(Runnable onChanged) {
		backgroundValidation = false;
		long generation = ++flowGeneration;
		String closed = gateMessage();
		if (closed != null) { fail(generation, closed, onChanged); return; }
		validationStarted = true;
		validationRequested = false;
		patreonTransition = PatreonTransition.NONE;
		clearBrowserWait();
		snapshot = new Snapshot(Status.CHECKING, false, false, "", "", "", "Verifying your Minecraft account…");
		notifyChanged(onChanged);
		beginMinecraftAuthentication(generation, onChanged);
	}

	/** Explicitly re-check entitlement after a membership purchase without discarding the Minecraft session. */
	public synchronized boolean refreshMembership(Runnable onChanged) {
		if (validationStarted) return false;
		backgroundValidation = false;
		if (sessionToken.isEmpty()) {
			retryMinecraftAuthentication(onChanged);
			return true;
		}
		validationStarted = true;
		validationRequested = false;
		patreonTransition = PatreonTransition.NONE;
		clearBrowserWait();
		requestStatus(sessionToken, ++flowGeneration, onChanged, true);
		return true;
	}

	public synchronized void startSignIn(String ignoredMinecraftUsername, Runnable onChanged) {
		backgroundValidation = false;
		if (sessionToken.isEmpty() || (snapshot.status() != Status.SIGNED_IN && snapshot.status() != Status.WAITING)) {
			retryMinecraftAuthentication(onChanged);
			return;
		}
		long generation = ++flowGeneration;
		String closed = gateMessage();
		if (closed != null) { fail(generation, closed, onChanged); return; }
		validationStarted = true;
		validationRequested = false;
		patreonTransition = PatreonTransition.CONNECT;
		clearBrowserWait();
		snapshot = accountSnapshot(Status.STARTING, "Creating a secure Patreon link…");
		notifyChanged(onChanged);

		JsonObject body = new JsonObject();
		body.addProperty("minecraft_username", currentMinecraftUsername());
		HttpRequest request = backendRequest(PATREON_LAUNCH_URI)
			.header("Content-Type", "application/json")
			.header("Authorization", "Bearer " + sessionToken)
			.POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body)))
			.build();
		exchange(request, HttpResponse.BodyHandlers.ofString())
			.whenComplete((response, error) -> handlePatreonLaunch(response, error, generation, onChanged));
	}

	public synchronized void unlinkPatreon(Runnable onChanged) {
		backgroundValidation = false;
		if (sessionToken.isEmpty() || !snapshot.patreonConnected()) {
			return;
		}
		long generation = ++flowGeneration;
		String closed = gateMessage();
		if (closed != null) { fail(generation, closed, onChanged); return; }
		validationStarted = true;
		validationRequested = false;
		patreonTransition = PatreonTransition.DISCONNECT;
		clearBrowserWait();
		snapshot = accountSnapshot(Status.STARTING, "Signing out of Patreon…");
		notifyChanged(onChanged);
		HttpRequest request = backendRequest(UNLINK_URI)
			.header("Content-Type", "application/json")
			.header("Authorization", "Bearer " + sessionToken)
			.POST(HttpRequest.BodyPublishers.ofString("{\"confirmed\":true}"))
			.build();
		exchange(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, error) -> {
			if (!isCurrent(generation)) return;
			if (error != null || response == null || response.statusCode() != 200) {
				fail(generation, "Could not sign out of Patreon. Your Minecraft session is kept; refresh access before retrying.", onChanged);
				return;
			}
			try {
				JsonObject payload = gson.fromJson(response.body(), JsonObject.class);
				if (booleanValue(payload, "patreon_connected")) throw new IllegalArgumentException("Patreon still connected");
				applySession(payload, generation, onChanged);
			} catch (Exception ignored) {
				fail(generation, "Could not confirm sign-out. Refresh access to check your account.", onChanged);
			}
		});
	}

	private void beginMinecraftAuthentication(long generation, Runnable onChanged) {
		if (!isCurrent(generation)) {
			return;
		}
		clearBrowserWait();
		patreonTransition = PatreonTransition.NONE;
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || minecraft.getUser() == null) {
			fail(generation, "Sign in to Minecraft, then try sharing again.", onChanged);
			return;
		}
		String username = sanitizeUsername(minecraft.getUser().getName());
		String accessToken = minecraft.getUser().getAccessToken();
		UUID profileId = minecraft.getUser().getProfileId();
		if (username.isEmpty() || accessToken == null || accessToken.isBlank() || profileId == null) {
			fail(generation, "A valid Minecraft sign-in is required for sharing.", onChanged);
			return;
		}
		snapshot = accountSnapshot(Status.CHECKING, "Verifying your Minecraft account…");
		notifyChanged(onChanged);

		JsonObject body = new JsonObject();
		body.addProperty("minecraft_username", username);
		HttpRequest.Builder builder = backendRequest(MINECRAFT_CHALLENGE_URI)
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body)));
		if (!sessionToken.isEmpty()) {
			builder.header("Authorization", "Bearer " + sessionToken);
		}
		exchange(builder.build(), HttpResponse.BodyHandlers.ofString())
			.whenComplete((response, error) -> handleMinecraftChallenge(
				response, error, accessToken, profileId, generation, onChanged));
	}

	private void handleMinecraftChallenge(
		HttpResponse<String> response,
		Throwable error,
		String accessToken,
		UUID profileId,
		long generation,
		Runnable onChanged
	) {
		if (!isCurrent(generation)) {
			return;
		}
		if (error != null || response == null || response.statusCode() != 201) {
			fail(generation, "Could not start Minecraft verification. Try again.", onChanged);
			return;
		}
		try {
			JsonObject payload = gson.fromJson(response.body(), JsonObject.class);
			String claimToken = string(payload, "claim_token");
			String serverId = string(payload, "server_id");
			if (claimToken.length() < 32 || serverId.isEmpty()) {
				throw new IllegalArgumentException("invalid challenge");
			}
			JsonObject join = new JsonObject();
			join.addProperty("accessToken", accessToken);
			join.addProperty("selectedProfile", profileId.toString().replace("-", ""));
			join.addProperty("serverId", serverId);
			HttpRequest request = HttpRequest.newBuilder(MINECRAFT_JOIN_URI)
				.timeout(REQUEST_TIMEOUT)
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(gson.toJson(join)))
				.build();
			exchange(request, HttpResponse.BodyHandlers.discarding())
				.whenComplete((joinResponse, joinError) -> handleMinecraftJoin(
					joinResponse, joinError, claimToken, generation, onChanged));
		} catch (Exception ignored) {
			fail(generation, "The backend returned an invalid Minecraft challenge.", onChanged);
		}
	}

	private void handleMinecraftJoin(
		HttpResponse<Void> response,
		Throwable error,
		String claimToken,
		long generation,
		Runnable onChanged
	) {
		if (!isCurrent(generation)) {
			return;
		}
		if (error != null || response == null || response.statusCode() != 204) {
			fail(generation, "Minecraft could not verify this account. Sign in again and retry.", onChanged);
			return;
		}
		JsonObject body = new JsonObject();
		body.addProperty("claim_token", claimToken);
		HttpRequest request = backendRequest(MINECRAFT_COMPLETE_URI)
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body)))
			.build();
		exchange(request, HttpResponse.BodyHandlers.ofString())
			.whenComplete((completeResponse, completeError) -> handleMinecraftComplete(
				completeResponse, completeError, generation, onChanged));
	}

	private void handleMinecraftComplete(
		HttpResponse<String> response,
		Throwable error,
		long generation,
		Runnable onChanged
	) {
		if (!isCurrent(generation)) {
			return;
		}
		if (error != null || response == null || response.statusCode() != 201) {
			fail(generation, "Could not finish Minecraft verification. Try again.", onChanged);
			return;
		}
		try {
			JsonObject payload = gson.fromJson(response.body(), JsonObject.class);
			String newToken = string(payload, "session_token");
			if (newToken.length() < 32 || !authStore.saveToken(newToken)) {
				throw new IllegalArgumentException("invalid session token");
			}
			sessionToken = newToken;
			applySession(payload, generation, onChanged);
		} catch (Exception ignored) {
			fail(generation, "The backend returned an invalid sharing session.", onChanged);
		}
	}

	private void handlePatreonLaunch(HttpResponse<String> response, Throwable error, long generation, Runnable onChanged) {
		if (!isCurrent(generation)) {
			return;
		}
		if (error != null || response == null || response.statusCode() != 201) {
			fail(generation, "Could not create the Patreon link. Try again.", onChanged);
			return;
		}
		try {
			JsonObject payload = gson.fromJson(response.body(), JsonObject.class);
			String link = payload.has("login_path") ? string(payload, "login_path") : string(payload, "login_url");
			URI loginUri = SharingBackend.loginUri(link);
			beginBrowserWait(generation, onChanged);
			browserOpener.accept(loginUri);
		} catch (Throwable ignored) {
			fail(generation, "Could not open the Patreon link. Try again.", onChanged);
		}
	}

	private void requestStatus(String token, long generation, Runnable onChanged, boolean restoring) {
		if (!isCurrent(generation) || endExpiredBrowserWait(generation, System.currentTimeMillis(), onChanged)) {
			return;
		}
		HttpRequest request = backendRequest(STATUS_URI)
			.header("Authorization", "Bearer " + token)
			.GET()
			.build();
		exchange(request, HttpResponse.BodyHandlers.ofString())
			.whenComplete((response, error) -> handleStatus(response, error, token, generation, onChanged, restoring));
	}

	private synchronized void handleStatus(
		HttpResponse<String> response,
		Throwable error,
		String token,
		long generation,
		Runnable onChanged,
		boolean restoring
	) {
		if (!isCurrent(generation) || endExpiredBrowserWait(generation, System.currentTimeMillis(), onChanged)) {
			return;
		}
		if (error != null || response == null) {
			if (restoring) {
				fail(generation, "Could not reach sharing services. Try again.", onChanged);
			} else {
				validationStarted = false;
			}
			return;
		}
		if (response.statusCode() == 200) {
			try {
				JsonObject payload = gson.fromJson(response.body(), JsonObject.class);
				if (!booleanValue(payload, "minecraft_verified")) {
					beginMinecraftAuthentication(generation, onChanged);
					return;
				}
				String sessionUsername = sanitizeUsername(string(payload, "minecraft_username"));
				if (restoring && !sessionUsername.equalsIgnoreCase(currentMinecraftUsername())) {
					clearToken();
					beginMinecraftAuthentication(generation, onChanged);
					return;
				}
				boolean connected = booleanValue(payload, "patreon_connected");
				if ((patreonTransition == PatreonTransition.CONNECT && !connected)
					|| (patreonTransition == PatreonTransition.DISCONNECT && connected)) {
					validationStarted = false;
					backgroundValidation = false;
					snapshot = accountSnapshot(Status.WAITING, browserWaitMessage());
					notifyChanged(onChanged);
					return;
				}
				applySession(payload, generation, onChanged);
				return;
			} catch (Exception ignored) {
				fail(generation, "The backend returned an invalid account response.", onChanged);
				return;
			}
		}
		if (response.statusCode() == 401 || response.statusCode() == 403) {
			clearToken();
			patreonTransition = PatreonTransition.NONE;
			beginMinecraftAuthentication(generation, onChanged);
			return;
		}
		if (restoring) {
			fail(generation, "Could not check sharing access right now. Try again.", onChanged);
		} else {
			validationStarted = false;
		}
	}

	private void applySession(JsonObject payload, long generation, Runnable onChanged) {
		if (!booleanValue(payload, "authenticated") || !booleanValue(payload, "minecraft_verified")) {
			throw new IllegalArgumentException("unverified session");
		}
		boolean patreonConnected = booleanValue(payload, "patreon_connected");
		boolean paid = patreonConnected && booleanValue(payload, "paid");
		SharingCreditPolicy.accept(sessionToken, payload);
		String message;
		if (paid) {
			message = "Waypoint sharing is active through Patreon.";
		} else if (patreonConnected) {
			message = SharingMembershipStatus.unavailable(string(payload, "membership_tier"));
		} else {
			message = "Free sharing is active through your Minecraft account.";
		}
		Snapshot previous = snapshot;
		boolean background = backgroundValidation;
		snapshot = new Snapshot(
			Status.SIGNED_IN,
			paid,
			patreonConnected,
			string(payload, "membership_tier"),
			string(payload, "display_name"),
			sanitizeUsername(string(payload, "minecraft_username")),
			message
		);
		validationStarted = false;
		backgroundValidation = false;
		patreonTransition = PatreonTransition.NONE;
		clearBrowserWait();
		LocalAccount local = localAccount.get();
		observedMinecraftUsername = currentMinecraftUsername();
		verifiedActivityAccount = snapshot.minecraftUsername().equalsIgnoreCase(local.username()) ? local.profileId() : "";
		savedSessionFailures = 0;
		savedSessionRetryAt = 0L;
		if (!background || !previous.equals(snapshot)) notifyChanged(onChanged);
	}

	/**
	 * Every request this service issues, which means sign-in, Minecraft
	 * verification, the Patreon launch and session revalidation.
	 *
	 * The release header is not optional. The backend decides who to keep serving
	 * by it, and a request without one is treated as pre-0.8.1, because 0.8.0
	 * never sent it and that absence is the only signal there is. These four
	 * endpoints omitted it, which meant a current client looked like 0.8.0 on
	 * exactly the requests it needs to authenticate at all: switching the legacy
	 * clients off would have locked 0.8.1 out of signing in.
	 *
	 * Never remove this header, and never add a backend request that lacks it.
	 */
	static HttpRequest.Builder backendRequest(URI uri) {
		return HttpRequest.newBuilder(uri)
			.timeout(REQUEST_TIMEOUT)
			.header("X-WSmoothie-Client", "wWaypoints")
			.header("X-WWaypoints-Version", ClientReleaseVersion.current());
	}

	/** The endpoints built by {@link #backendRequest}, for the guard test. */
	static URI[] authenticationEndpoints() {
		return new URI[]{MINECRAFT_CHALLENGE_URI, MINECRAFT_COMPLETE_URI, PATREON_LAUNCH_URI, STATUS_URI, UNLINK_URI};
	}

	private Snapshot accountSnapshot(Status status, String message) {
		Snapshot current = snapshot;
		return new Snapshot(status, current.paid(), current.patreonConnected(), current.membershipTier(),
			current.displayName(), current.minecraftUsername(), message);
	}

	private synchronized boolean isCurrent(long generation) {
		return generation == flowGeneration && !SharingAvailability.outdated();
	}

	private <T> CompletableFuture<HttpResponse<T>> exchange(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
		if (!SharingLaunchGate.SHARED.open())
			return CompletableFuture.failedFuture(SharingLaunchGate.SHARED.closedError());
		return httpClient.sendAsync(request, handler).thenApply(response -> {
			// Mojang ownership proof is a separate service, not a release-policy authority.
			if (!request.uri().equals(MINECRAFT_JOIN_URI)) {
				if (response.statusCode() == SharingRetryBackoff.DEPRECATED)
					SharingLaunchGate.SHARED.markBlocked(SharingBlockReason.fromResponse(response));
			}
			if (SharingAvailability.outdated()) throw SharingLaunchGate.SHARED.closedError();
			return response;
		});
	}

	private synchronized void beginBrowserWait(long generation, Runnable onChanged) {
		browserWaitUntil = System.currentTimeMillis() + BROWSER_WAIT_MS;
		// The backend account event completes this flow; waiting sends no HTTP requests.
		validationStarted = false;
		snapshot = accountSnapshot(Status.WAITING, browserWaitMessage());
		notifyChanged(onChanged);
		CompletableFuture.runAsync(() -> endExpiredBrowserWait(generation, System.currentTimeMillis(), onChanged),
			CompletableFuture.delayedExecutor(BROWSER_WAIT_MS, TimeUnit.MILLISECONDS));
	}

	private String browserWaitMessage() {
		long seconds = Math.max(0L, (browserWaitUntil - System.currentTimeMillis() + 999L) / 1000L);
		return (patreonTransition == PatreonTransition.DISCONNECT ? "Confirm sign-out" : "Finish connecting Patreon")
			+ " in your browser. If it sends you back here, choose Restart connection. Waiting for its update for " + seconds + " more seconds.";
	}

	/** Invalidates late browser responses while preserving the verified Minecraft account. */
	synchronized boolean endExpiredBrowserWait(long generation, long now, Runnable onChanged) {
		if (!isCurrent(generation)) return true;
		if (browserWaitUntil == 0L || now < browserWaitUntil) return false;
		++flowGeneration;
		validationStarted = false;
		backgroundValidation = false;
		patreonTransition = PatreonTransition.NONE;
		clearBrowserWait();
		snapshot = accountSnapshot(Status.SIGNED_IN,
			"Browser check ended. Open Patreon again to retry, or refresh access after finishing in your browser.");
		notifyChanged(onChanged);
		return true;
	}

	private void clearBrowserWait() {
		browserWaitUntil = 0L;
	}

	private void fail(long generation, String message, Runnable onChanged) {
		if (!isCurrent(generation)) {
			return;
		}
		validationStarted = false;
		patreonTransition = PatreonTransition.NONE;
		clearBrowserWait();
		// A transient refresh failure does not revoke the verified Minecraft session or its folders.
		// Drop cached paid access until the server can validate membership again.
		Snapshot current = snapshot;
		snapshot = backgroundValidation && !sessionToken.isEmpty()
			? new Snapshot(Status.SIGNED_IN, false, current.patreonConnected(), "", current.displayName(),
				current.minecraftUsername(), "Membership could not be refreshed. Free sharing remains available; refresh access to retry.")
			: accountSnapshot(Status.ERROR, message);
		backgroundValidation = false;
		// Messages and invitations wait for this check, so a failed one is repeated a few times
		// instead of leaving them waiting for the next account event.
		if (!sessionToken.isEmpty() && verifiedSessionToken().isEmpty() && savedSessionFailures < MAX_SAVED_SESSION_RETRIES)
			savedSessionRetryAt = System.currentTimeMillis() + (SAVED_SESSION_RETRY_MS << savedSessionFailures++);
		notifyChanged(onChanged);
	}

	private void clearToken() {
		backgroundValidation = false;
		clearBrowserWait();
		verifiedActivityAccount = "";
		sessionToken = "";
		authStore.clear();
	}

	private String currentMinecraftUsername() { return sanitizeUsername(localAccount.get().username()); }

	private static LocalAccount minecraftAccount() {
		Minecraft minecraft = Minecraft.getInstance();
		var user = minecraft != null ? minecraft.getUser() : null;
		if (user == null) return new LocalAccount("", "");
		return new LocalAccount(user.getName(), user.getProfileId() != null ? user.getProfileId().toString() : "");
	}

	private static String sanitizeUsername(String username) {
		if (username == null) {
			return "";
		}
		String value = username.trim();
		return value.matches("[A-Za-z0-9_]{3,16}") ? value : "";
	}

	private static boolean booleanValue(JsonObject payload, String key) {
		return payload != null && payload.has(key) && !payload.get(key).isJsonNull() && payload.get(key).getAsBoolean();
	}

	private static String string(JsonObject payload, String key) {
		return payload != null && payload.has(key) && !payload.get(key).isJsonNull() ? payload.get(key).getAsString().trim() : "";
	}

	private static void notifyChanged(Runnable callback) {
		if (callback == null) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null) {
			minecraft.execute(callback);
		}
	}

	private enum PatreonTransition {
		NONE,
		CONNECT,
		DISCONNECT
	}

	public enum Status {
		SIGNED_OUT,
		CHECKING,
		STARTING,
		WAITING,
		SIGNED_IN,
		ERROR
	}

	public record Snapshot(
		Status status,
		boolean paid,
		boolean patreonConnected,
		String membershipTier,
		String displayName,
		String minecraftUsername,
		String message
	) {
	}
}
