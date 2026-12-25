package com.wwaypoints.client.sharing;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.client.hoplite.HoplitePartyIntegration;
import net.minecraft.client.Minecraft;

import java.lang.ref.WeakReference;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/** Game-thread coordinator for one specific command, using the existing party refresh stream. */
public final class PartyWarpService {
	private static final PartyWarpService INSTANCE = new PartyWarpService();
	private final SharingApiClient api = new SharingApiClient();
	private Session session;
	// Weak because a server connection keeps its whole world loaded.
	private WeakReference<Object> connection = new WeakReference<>(null);
	private SharingApiClient.WaypointParty observed;
	private PartyWarpState state = PartyWarpState.NONE;
	private Boolean publishedAllow;
	private Boolean attemptedAllow;
	private int policyFailures;
	private boolean policyPending, requestPending, claimPending;
	private long policyRetryAt, claimRetryAt;
	private String consumedRequest = "";
	private String diagnosticAvailability = "";

	private PartyWarpService() { }
	public static PartyWarpService get() { return INSTANCE; }

	void tick(Minecraft client, SharingWorldContext context, String token) {
		var party = PartySyncService.get();
		var info = party.snapshot();
		var latest = party.latestParty();
		Session next = latest == null || info.localOnly() || !info.present() || !integrationAvailable() ? null
			: new Session(token, info.partyId(), info.owner(), latest.contextEpoch(), context.serverKey(), context.instanceKey());
		if (!java.util.Objects.equals(session, next) || connection.get() != client.getConnection()) {
			reset(next, client.getConnection());
		}
		if (session == null || !party.onCurrentNetwork() || !HoplitePartyIntegration.managesLinkedParty()) return;
		String availability = disabledReason() + "; leader=" + HoplitePartyIntegration.canExecutePartyWarp();
		if (!availability.equals(diagnosticAvailability)) {
			diagnosticAvailability = availability;
			trace("availability " + availability);
		}
		if (observed != latest) {
			observed = latest;
			state = latest.warp();
			trace("observed request=" + !state.requestId().isEmpty() + " remaining_ms="
				+ (state.requestExpiresAt() - System.currentTimeMillis()));
			policyFailures = 0;
		}
		// Free-only shells and paused parties add no policy, claim, or warp traffic.
		if (!powered(info) || !state.supported()) return;
		if (!HoplitePartyIntegration.canExecutePartyWarp()) return;
		boolean allow = localAllowed();
		if (!Boolean.valueOf(allow).equals(attemptedAllow)) { policyFailures = 0; attemptedAllow = allow; }
		long now = System.currentTimeMillis();
		if ((!Boolean.valueOf(allow).equals(publishedAllow) || !state.policyReady())
			&& policyFailures < 3 && !policyPending && now >= policyRetryAt) {
			publishPolicy(client, context, allow);
		}
		if (allow && state.claimable(info.owner(), now) && !state.requestId().equals(consumedRequest)
			&& !claimPending && now >= claimRetryAt) claim(client, context);
	}

	public String disabledReason() {
		if (SharingAvailability.blocked()) return SharingAvailability.hint();
		if (!ServerFeaturePolicy.allowsMod()) return "This server has disabled wWaypoints.";
		var info = PartySyncService.get().snapshot();
		if (info.owned()) return state.disabledReason(powered(info),
			PartySyncService.get().onCurrentNetwork() && HoplitePartyIntegration.canExecutePartyWarp(),
			true, localAllowed(), info.owner(), System.currentTimeMillis(), false);
		boolean available = PartySyncService.get().onCurrentNetwork() && HoplitePartyIntegration.managesLinkedParty()
			&& info.ownerWwaypointsUser() && info.ownerConnected() && currentSession();
		return state.disabledReason(powered(info), available, info.owned(), localAllowed(), info.owner(),
			System.currentTimeMillis(), requestPending);
	}

	public void request(Consumer<WaypointSharingService.Result<String>> callback) {
		String reason = disabledReason();
		if (!reason.isEmpty()) { complete(callback, WaypointSharingService.Result.failure(reason)); return; }
		if (PartySyncService.get().snapshot().owned()) {
			boolean sent = HoplitePartyIntegration.executeOwnPartyWarp();
			complete(callback, sent ? WaypointSharingService.Result.success("Party warp sent.")
				: WaypointSharingService.Result.failure("Your Hoplite party leadership must be confirmed before warping."));
			return;
		}
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = SharingContextResolver.resolve(client);
		Session expected = session;
		Object expectedConnection = connection.get();
		requestPending = true;
		trace("request started");
		api.partyWarp(expected.token(), context, expected.partyId()).whenComplete((value, error) -> client.execute(() -> {
			if (!acceptCallback(expected, expectedConnection)) {
				complete(callback, WaypointSharingService.Result.failure("The party or connection changed.")); return;
			}
			requestPending = false;
			trace("request " + outcome(error));
			if (error == null) state = value;
			PartySyncService.get().requestImmediateSync();
			complete(callback, error == null ? WaypointSharingService.Result.success("Party warp requested.")
				: WaypointSharingService.Result.failure(message(error)));
		}));
	}

	private void publishPolicy(Minecraft client, SharingWorldContext context, boolean allow) {
		Session expected = session;
		Object expectedConnection = connection.get();
		policyPending = true;
		api.partyWarpPolicy(expected.token(), context, expected.partyId(), allow).whenComplete((value, error) -> client.execute(() -> {
			if (!acceptCallback(expected, expectedConnection)) return;
			policyPending = false;
			policyRetryAt = System.currentTimeMillis() + (error == null ? 0 : 10_000);
			if (error == null) { publishedAllow = allow; state = value; policyFailures = 0; }
			else policyFailures++;
			trace("policy allow=" + allow + " " + outcome(error));
		}));
	}

	private void claim(Minecraft client, SharingWorldContext context) {
		Session expected = session;
		Object expectedConnection = connection.get();
		String requestId = state.requestId();
		long expiresAt = state.requestExpiresAt();
		claimPending = true;
		trace("claim started remaining_ms=" + (expiresAt - System.currentTimeMillis()));
		api.claimPartyWarp(expected.token(), context, expected.partyId(), requestId).whenComplete((claimed, error) -> client.execute(() -> {
			if (!acceptCallback(expected, expectedConnection)) return;
			claimPending = false;
			trace("claim " + outcome(error) + " claimed=" + claimed);
			claimRetryAt = System.currentTimeMillis() + 1_000;
			if (error != null || !Boolean.TRUE.equals(claimed)) return;
			consumedRequest = requestId;
			// Recheck consent, native leadership and exact connection after the asynchronous claim.
			if (localAllowed() && powered(PartySyncService.get().snapshot())
				&& System.currentTimeMillis() < expiresAt && HoplitePartyIntegration.canExecutePartyWarp()) {
				HoplitePartyIntegration.executePartyWarp();
				trace("fixed warp command dispatched");
			} else {
				trace("execution rejected by consent, power, expiry or native leadership recheck");
			}
		}));
	}

	private boolean currentSession() { return session != null && valid(session, connection.get()); }

	private boolean acceptCallback(Session expected, Object expectedConnection) {
		if (valid(expected, expectedConnection)) return true;
		// Invalidate the whole operation lifecycle, including pending flags, when integration
		// is disabled between ticks. An older callback must not reset a newer session.
		if (session == expected) reset(null, connection.get());
		trace("callback discarded after session or connection change");
		return false;
	}

	private boolean valid(Session expected, Object expectedConnection) {
		if (expected == null || expected != session || connection.get() != expectedConnection) return false;
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext current = SharingContextResolver.resolve(client);
		var info = PartySyncService.get().snapshot();
		var latest = PartySyncService.get().latestParty();
		return client.getConnection() == expectedConnection && current != null
			&& expected.server().equals(current.serverKey()) && expected.instance().equals(current.instanceKey())
			&& expected.token().equals(SharingAuthService.get().sessionToken())
			&& expected.partyId().equals(info.partyId()) && expected.owner().equals(info.owner())
			&& latest != null && expected.epoch() == latest.contextEpoch()
			&& integrationAvailable();
	}

	private static boolean integrationAvailable() {
		return !SharingAvailability.blocked() && ServerFeaturePolicy.allowsMod() && HoplitePartyIntegration.managesLinkedParty();
	}

	private void reset(Session next, Object nextConnection) {
		session = next; connection = new WeakReference<>(nextConnection); observed = null; state = PartyWarpState.NONE;
		publishedAllow = null; policyPending = false; requestPending = false; claimPending = false;
		attemptedAllow = null; policyFailures = 0;
		policyRetryAt = 0; claimRetryAt = 0; consumedRequest = "";
	}

	static boolean powered(PartySyncService.Info info) {
		return info.present() && !info.localOnly() && info.active() && info.canEdit();
	}
	private static boolean localAllowed() {
		var cfg = WaypointsClient.getConfig();
		return cfg != null && cfg.hopliteAllowPartyWarp;
	}
	private static String outcome(Throwable error) {
		if (error == null) return "succeeded";
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		return cause instanceof SharingApiClient.SharingApiException apiError
			? "failed code=" + apiError.errorCode() : "failed type=" + cause.getClass().getSimpleName();
	}
	private static void trace(String event) {
		if (Boolean.getBoolean("wwaypoints.partyTiming"))
			com.wwaypoints.WaypointsMod.LOGGER.info("[Party warp] {}", event);
	}
	private static void complete(Consumer<WaypointSharingService.Result<String>> callback, WaypointSharingService.Result<String> result) {
		if (callback != null) callback.accept(result);
	}
	private static String message(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		if (cause instanceof SharingApiClient.SharingApiException apiError) return switch (apiError.errorCode()) {
			case "party_warp_unpowered" -> "This party is not powered by a Patreon member. Warp is unavailable.";
			case "party_warp_disabled" -> "The party leader has this feature disabled.";
			case "party_warp_cooldown" -> "Teammate warp requests share a server-enforced 15-second cooldown.";
			case "party_warp_unavailable", "party_warp_expired" -> "The party leader is unavailable. Try again when they are connected.";
			default -> "The party warp request could not be completed.";
		};
		return "Could not reach the party warp service.";
	}
	private record Session(String token, String partyId, String owner, long epoch, String server, String instance) { }
}
