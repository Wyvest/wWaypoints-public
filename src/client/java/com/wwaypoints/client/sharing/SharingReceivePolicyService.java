package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Each popup captures its authenticated account; account changes invalidate outstanding work. */
public final class SharingReceivePolicyService {
	private static SharingReceivePolicyEditor editor;
	private static String editorToken = "";
	private static long editorRestore = -1;
	private static long editorEpoch;

	/** Share pending drafts across inline and popup editors without persisting account credentials. */
	public static SharingReceivePolicyEditor editor() {
		String token = SharingAuthService.get().verifiedSessionToken();
		long restore = com.wwaypoints.client.LiveBackupRestore.generation();
		if (editor == null || !editorToken.equals(token) || editorRestore != restore) {
			editorToken = token;
			editorRestore = restore;
			long epoch = ++editorEpoch;
			var service = new SharingReceivePolicyService();
			editor = new SharingReceivePolicyEditor(service::load, service::save,
				net.minecraft.client.Minecraft.getInstance()::execute,
				() -> epoch == editorEpoch && service.currentAccount()
					&& restore == com.wwaypoints.client.LiveBackupRestore.generation(),
				() -> WaypointSharingService.get().requestSync());
			var memory = new SharingReceivePolicyMemory(com.wwaypoints.client.compat.LoaderPlatform.configFolder()
				.resolve("wwaypoints-sharing-prevention.json"));
			String account = net.minecraft.client.Minecraft.getInstance().getUser().getProfileId().toString();
			editor.preventionMemory(memory.get(account), value -> memory.save(account, value));
		}
		return editor;
	}
	private final SharingHttpTransport transport = SharingHttpTransport.production(
		SharingBackend.endpoint("/api/v1/sharing/"));
	private final Gson gson = new Gson();
	private final String token = SharingAuthService.get().verifiedSessionToken();

	public CompletableFuture<SharingReceivePolicy> load() {
		return request("receive-policy", "GET", null).thenApply(this::policy);
	}

	public CompletableFuture<SharingReceivePolicy> save(SharingReceivePolicy policy) {
		return request("receive-policy", "PUT", gson.toJson(policy)).thenApply(this::policy);
	}

	public CompletableFuture<SharingReceivePolicy.Player> lookup(String username) {
		if (username == null || !username.matches("[A-Za-z0-9_]{3,16}")) {
			return CompletableFuture.failedFuture(new IllegalArgumentException("Enter a Minecraft username (3–16 letters, numbers or underscores)."));
		}
		return request("receive-policy/lookup?username=" + URLEncoder.encode(username, StandardCharsets.UTF_8), "GET", null)
			.thenApply(value -> new SharingReceivePolicy.Player(value.get("uuid").getAsString(), value.get("username").getAsString()));
	}

	private SharingReceivePolicy policy(JsonObject value) {
		SharingReceivePolicy parsed = gson.fromJson(value, SharingReceivePolicy.class);
		return new SharingReceivePolicy(parsed.mode(), parsed.players());
	}

	private CompletableFuture<JsonObject> request(String path, String method, String body) {
		if (!currentAccount()) return CompletableFuture.failedFuture(new IllegalStateException("Verify your Minecraft account, then reopen this menu."));
		return transport.request(token, path, method, body).thenApply(response -> {
			if (!currentAccount()) throw new IllegalStateException("Minecraft account changed. Reopen this menu.");
			if (response.statusCode() != 200) {
				String message = switch (response.statusCode()) {
					case 401 -> "Verify your Minecraft account, then reopen this menu.";
					case 404 -> path.contains("lookup") ? "No Minecraft player found with that username." : "Receive settings are not available on the backend yet.";
					case 429 -> "Too many requests. Please try again shortly.";
					default -> "Could not update receive settings. Please try again.";
				};
				throw new IllegalStateException(message);
			}
			return gson.fromJson(response.body(), JsonObject.class);
		});
	}

	private boolean currentAccount() {
		return !token.isBlank() && token.equals(SharingAuthService.get().verifiedSessionToken());
	}

	public static String errorMessage(Throwable error) {
		if (SharingRetryBackoff.isDeprecated(error) || SharingRetryBackoff.isThrottled(error)) return SharingFailureMessages.message(error);
		while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
		return error instanceof IllegalArgumentException || error instanceof IllegalStateException
			? error.getMessage() : "Could not reach sharing services. Please try again.";
	}
}
