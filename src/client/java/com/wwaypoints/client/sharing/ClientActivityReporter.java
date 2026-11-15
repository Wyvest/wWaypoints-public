package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;
import net.minecraft.SharedConstants;
import com.wwaypoints.client.compat.LoaderPlatform;
import java.util.concurrent.CompletableFuture;

/** Registers runtime activity once; an idle account generates no analytics requests. */
final class ClientActivityReporter {
	private static final ClientActivityReporter INSTANCE = new ClientActivityReporter();
	private final ClientActivityCadence cadence = new ClientActivityCadence();
	private CompletableFuture<Integer> pending;
	private String activeAccount = "", activeToken = "";
	static ClientActivityReporter get() { return INSTANCE; }

	synchronized void tick(Minecraft client, SharingAuthService auth) {
		var user = client != null ? client.getUser() : null;
		var snapshot = auth.snapshot();
		String token = auth.sessionToken();
		boolean verified = snapshot.status() == SharingAuthService.Status.SIGNED_IN
			&& user != null && user.getProfileId() != null && !token.isBlank()
			&& auth.activityAccount().equals(user.getProfileId().toString())
			&& snapshot.minecraftUsername().equalsIgnoreCase(user.getName());
		String identity = verified ? user.getProfileId().toString() : "";
		if (!verified || ClientReleaseVersion.current().isEmpty()) { pause(); return; }
		if (!activeAccount.equals(identity) || !activeToken.equals(token)) {
			pause();
			activeAccount = identity;
			activeToken = token;
		}
		long now = System.currentTimeMillis();
		var ticket = cadence.begin(identity, token, now);
		if (ticket == null) return;
		try {
			// Use the running game, not the oldest version in this artifact's compatibility cohort.
			//? if >=1.21.6
			String minecraftVersion = SharedConstants.getCurrentVersion().name();
			//? if <1.21.6
			//String minecraftVersion = SharedConstants.getCurrentVersion().getName();
			pending = SharingHttpTransport.reportActivity(token, ClientReleaseVersion.current(), minecraftVersion, LoaderPlatform.loaderName(), developmentInstance());
			// The completion clock is read when the exchange finishes, not when it
			// started, so a twelve-second timeout does not shorten the backoff it
			// earns.
			pending.whenComplete((status, error) -> {
				Throwable cause = error;
				while (cause instanceof java.util.concurrent.CompletionException && cause.getCause() != null) cause = cause.getCause();
				int result = cause instanceof SharingApiClient.SharingApiException api ? api.statusCode()
					: error == null && status != null ? status : 0;
				cadence.complete(ticket, result, System.currentTimeMillis(), SharingRetryBackoff.retryAfterMillis(error));
			});
		} catch (RuntimeException ignored) {
			cadence.complete(ticket, 0, now);
		}
	}

	static boolean developmentInstance() {
		return Boolean.getBoolean("wwaypoints.devCommands")
			|| Boolean.getBoolean("wwaypoints.partyTiming")
			|| Boolean.getBoolean("wwaypoints.hopliteCapture");
	}

	synchronized void pause() {
		cadence.pause();
		if (pending != null) pending.cancel(true);
		pending = null;
		activeAccount = "";
		activeToken = "";
	}
}
