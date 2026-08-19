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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class SharingAuthService {
	private static final URI LAUNCH_URI = URI.create("https://backend.wsmoothie.com/api/v1/oauth/patreon/launch");
	private static final URI STATUS_URI = URI.create("https://backend.wsmoothie.com/api/v1/oauth/patreon/status");
	private static final URI UNLINK_URI = URI.create("https://backend.wsmoothie.com/unlink");
	private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(12);
	private static final long POLL_SECONDS = 2L;
	private static final SharingAuthService INSTANCE = new SharingAuthService(
		HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build(),
		new PatreonAuthStore()
	);

	private final HttpClient httpClient;
	private final PatreonAuthStore authStore;
	private final Gson gson = new Gson();
	private volatile Snapshot snapshot;
	private volatile String sessionToken;
	private volatile long flowGeneration;
	private volatile boolean validationStarted;

	SharingAuthService(HttpClient httpClient, PatreonAuthStore authStore) {
		this.httpClient = Objects.requireNonNull(httpClient);
		this.authStore = Objects.requireNonNull(authStore);
		this.sessionToken = authStore.loadToken();
		this.snapshot = sessionToken.isEmpty()
			? Snapshot.signedOut()
			: new Snapshot(Status.CHECKING, false, "", "", "Checking Patreon membership…");
	}

	public static SharingAuthService get() {
		return INSTANCE;
	}

	public Snapshot snapshot() {
		return snapshot;
	}

	String sessionToken() {
		return sessionToken;
	}

	public synchronized void ensureValidated(Runnable onChanged) {
		if (sessionToken.isEmpty() || validationStarted || snapshot.status() == Status.SIGNED_IN) {
			return;
		}
		validationStarted = true;
		long generation = ++flowGeneration;
		requestStatus(sessionToken, generation, onChanged, true);
	}

	public synchronized void startSignIn(String minecraftUsername, Runnable onChanged) {
		long generation = ++flowGeneration;
		validationStarted = true;
		snapshot = new Snapshot(Status.STARTING, false, "", "", "Creating a secure sign-in link…");
		notifyChanged(onChanged);

		JsonObject body = new JsonObject();
		body.addProperty("minecraft_username", sanitizeUsername(minecraftUsername));
		HttpRequest request = HttpRequest.newBuilder(LAUNCH_URI)
			.timeout(REQUEST_TIMEOUT)
			.header("Content-Type", "application/json")
			.header("X-WSmoothie-Client", "wWaypoints")
			.POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body)))
			.build();
		httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
			.whenComplete((response, error) -> handleLaunch(response, error, generation, onChanged));
	}

	public synchronized void unlinkPatreon(Runnable onChanged) {
		++flowGeneration;
		validationStarted = false;
		clearToken();
		snapshot = Snapshot.signedOut();
		notifyChanged(onChanged);

		try {
			Util.getPlatform().openUri(UNLINK_URI);
		} catch (Throwable ignored) {
			// The local session is still safely removed if the browser cannot open.
		}
	}

	private void handleLaunch(HttpResponse<String> response, Throwable error, long generation, Runnable onChanged) {
		if (!isCurrent(generation)) {
			return;
		}
		if (error != null || response == null || response.statusCode() != 201) {
			fail(generation, "Could not create the Patreon sign-in link. Try again.", onChanged);
			return;
		}
		try {
			JsonObject payload = gson.fromJson(response.body(), JsonObject.class);
			String loginUrl = string(payload, "login_url");
			String claimToken = string(payload, "claim_token");
			URI loginUri = URI.create(loginUrl);
			if (!"https".equalsIgnoreCase(loginUri.getScheme())
				|| !"backend.wsmoothie.com".equalsIgnoreCase(loginUri.getHost())
				|| claimToken.length() < 32) {
				throw new IllegalArgumentException("invalid launch response");
			}
			sessionToken = claimToken;
			if (!authStore.saveToken(claimToken)) {
				throw new IllegalStateException("could not save client session");
			}
			snapshot = new Snapshot(Status.WAITING, false, "", "", "Finish signing in in your browser.");
			notifyChanged(onChanged);
			openBrowser(loginUri, generation, onChanged);
			pollLater(claimToken, generation, onChanged);
		} catch (Exception ignored) {
			clearToken();
			fail(generation, "The backend returned an invalid sign-in link. Try again.", onChanged);
		}
	}

	private void openBrowser(URI loginUri, long generation, Runnable onChanged) {
		try {
			Util.getPlatform().openUri(loginUri);
		} catch (Throwable ignored) {
			fail(generation, "Could not open your browser. Check your system browser settings and try again.", onChanged);
		}
	}

	private void pollLater(String token, long generation, Runnable onChanged) {
		CompletableFuture.runAsync(
			() -> requestStatus(token, generation, onChanged, false),
			CompletableFuture.delayedExecutor(POLL_SECONDS, TimeUnit.SECONDS)
		);
	}

	private void requestStatus(String token, long generation, Runnable onChanged, boolean restoring) {
		if (!isCurrent(generation)) {
			return;
		}
		HttpRequest request = HttpRequest.newBuilder(STATUS_URI)
			.timeout(REQUEST_TIMEOUT)
			.header("Authorization", "Bearer " + token)
			.header("X-WSmoothie-Client", "wWaypoints")
			.GET()
			.build();
		httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
			.whenComplete((response, error) -> handleStatus(response, error, token, generation, onChanged, restoring));
	}

	private void handleStatus(
		HttpResponse<String> response,
		Throwable error,
		String token,
		long generation,
		Runnable onChanged,
		boolean restoring
	) {
		if (!isCurrent(generation)) {
			return;
		}
		if (error != null || response == null) {
			if (restoring) {
				validationStarted = false;
				fail(generation, "Could not check Patreon right now. Try again.", onChanged);
			} else {
				pollLater(token, generation, onChanged);
			}
			return;
		}
		if (response.statusCode() == 202) {
			snapshot = new Snapshot(Status.WAITING, false, "", "", "Finish signing in in your browser.");
			notifyChanged(onChanged);
			pollLater(token, generation, onChanged);
			return;
		}
		if (response.statusCode() == 200) {
			try {
				JsonObject payload = gson.fromJson(response.body(), JsonObject.class);
				if (!payload.has("authenticated") || !payload.get("authenticated").getAsBoolean()) {
					throw new IllegalArgumentException("not authenticated");
				}
				boolean paid = payload.has("paid") && payload.get("paid").getAsBoolean();
				snapshot = new Snapshot(
					Status.SIGNED_IN,
					paid,
					string(payload, "membership_tier"),
					string(payload, "display_name"),
					paid ? "Your paid Patreon plan is active." : "You are signed in on the free plan."
				);
				validationStarted = false;
				notifyChanged(onChanged);
				return;
			} catch (Exception ignored) {
				fail(generation, "The backend returned an invalid account response.", onChanged);
				return;
			}
		}
		if (response.statusCode() == 401 || response.statusCode() == 403) {
			clearToken();
			validationStarted = false;
			snapshot = restoring ? Snapshot.signedOut() : new Snapshot(Status.ERROR, false, "", "", "The sign-in link expired. Try again.");
			notifyChanged(onChanged);
			return;
		}
		if (restoring) {
			validationStarted = false;
			fail(generation, "Could not check Patreon right now. Try again.", onChanged);
		} else {
			pollLater(token, generation, onChanged);
		}
	}

	private synchronized boolean isCurrent(long generation) {
		return generation == flowGeneration;
	}

	private void fail(long generation, String message, Runnable onChanged) {
		if (!isCurrent(generation)) {
			return;
		}
		snapshot = new Snapshot(Status.ERROR, false, "", "", message);
		notifyChanged(onChanged);
	}

	private void clearToken() {
		sessionToken = "";
		authStore.clear();
	}

	private static String sanitizeUsername(String username) {
		if (username == null) {
			return "";
		}
		String value = username.trim();
		return value.matches("[A-Za-z0-9_]{3,16}") ? value : "";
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

	public enum Status {
		SIGNED_OUT,
		CHECKING,
		STARTING,
		WAITING,
		SIGNED_IN,
		ERROR
	}

	public record Snapshot(Status status, boolean paid, String membershipTier, String displayName, String message) {
		static Snapshot signedOut() {
			return new Snapshot(Status.SIGNED_OUT, false, "", "", "Sign in with Patreon to use Sharing.");
		}
	}
}
