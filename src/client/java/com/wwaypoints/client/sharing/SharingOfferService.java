package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Optional offers are server policy, never paid entitlement or automatic party consent. */
public final class SharingOfferService {
	private static final SharingOfferService INSTANCE = new SharingOfferService();
	private final SharingApiClient api = new SharingApiClient();
	private Offer offer = Offer.disabled();
	private String session = "";
	private long nextRefresh;
	private boolean scheduled, pending;
	public static SharingOfferService get() { return INSTANCE; }

	public synchronized Offer snapshot() {
		return session.equals(SharingAuthService.get().sessionToken()) ? offer : Offer.disabled();
	}

	/** Called by offer UI only; this never starts Minecraft or Patreon authentication. */
	public synchronized void refresh() {
		var auth = SharingAuthService.get();
		String token = auth.sessionToken();
		if (auth.snapshot().status() != SharingAuthService.Status.SIGNED_IN || token.isBlank()) {
			session = ""; offer = Offer.disabled(); pending = false; scheduled = false; return;
		}
		if (!token.equals(session)) {
			session = token; offer = Offer.disabled(); pending = false; scheduled = false;
		}
		long now = System.nanoTime();
		if (pending || scheduled && now - nextRefresh < 0) return;
		pending = true; scheduled = true; nextRefresh = now + TimeUnit.SECONDS.toNanos(30);
		api.request(token, "offers", "GET", null).thenApply(response -> {
			api.requireSuccess(response, 200); return Offer.parse(api.object(response));
		}).whenComplete((value, error) -> {
			synchronized (this) {
				if (!session.equals(token)) return;
				pending = false;
				offer = error == null ? value : Offer.disabled();
				if (error != null) nextRefresh = System.nanoTime() + TimeUnit.MINUTES.toNanos(5);
			}
		});
	}

	public void powerParty(Consumer<WaypointSharingService.Result<String>> callback) {
		var client = Minecraft.getInstance();
		var service = PartySyncService.get();
		var party = service.snapshot();
		var context = SharingContextResolver.resolve(client);
		String token = SharingAuthService.get().sessionToken();
		if (!snapshot().partyAvailable() || !party.present() || !service.onCurrentNetwork()
			|| context == null || token.isBlank()) {
			callback.accept(WaypointSharingService.Result.failure("Free party powering is unavailable. Reopen the offer to refresh it."));
			return;
		}
		if (party.localOnly()) {
			// Normal roster synchronization sends invitations after the explicitly powered create.
			service.createForPromotion(party.owner(), callback);
			return;
		}
		power(token, context, party.owner(), List.of(), null, party.partyId()).whenComplete((value, error) -> client.execute(() -> {
			if (!token.equals(SharingAuthService.get().sessionToken()) || !service.snapshot().partyId().equals(party.partyId())) {
				callback.accept(WaypointSharingService.Result.failure("Your account or party changed. Reopen the party."));
				return;
			}
			service.requestImmediateSync();
			callback.accept(error == null ? WaypointSharingService.Result.success("Party powered for free.")
				: WaypointSharingService.Result.failure("Could not power this party. The promotion or your membership may have changed."));
		}));
	}

	CompletableFuture<SharingApiClient.WaypointParty> power(String token, SharingWorldContext context,
		String host, List<String> members, JsonObject folder, String partyId) {
		JsonObject body = SharingApiClient.contextJson(context);
		body.addProperty("host_username", host);
		body.add("members", new com.google.gson.Gson().toJsonTree(members));
		if (folder != null) body.add("folder", folder);
		if (partyId != null) body.addProperty("party_id", partyId);
		return api.request(token, "party/power-free", "POST", body).thenApply(response -> {
			if (response.statusCode() != 200) api.requireSuccess(response, 201);
			return SharingApiClient.parseParty(api.object(response), response.presenceObservedAt());
		});
	}

	public record Offer(boolean enabled, boolean active, LocalDate expiresOn, boolean trialAvailable, long revision) {
		static Offer disabled() { return new Offer(false, false, null, false, 0); }
		static Offer parse(JsonObject value) {
			String date = value.has("party_promotion_expires_on") && !value.get("party_promotion_expires_on").isJsonNull()
				? value.get("party_promotion_expires_on").getAsString() : "";
			return new Offer(value.get("party_promotion_enabled").getAsBoolean(), value.get("party_promotion_active").getAsBoolean(),
				date.isEmpty() ? null : LocalDate.parse(date), value.get("patreon_trial_available").getAsBoolean(), value.get("revision").getAsLong());
		}
		public boolean partyAvailable() { return partyAvailableAt(java.time.Instant.now()); }
		boolean partyAvailableAt(java.time.Instant now) {
			return enabled && active && expiresOn != null && now.isBefore(expiresOn.atStartOfDay(ZoneId.of("America/Toronto")).toInstant());
		}
	}
}
