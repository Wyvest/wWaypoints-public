package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Optional offers are server policy, never paid entitlement or automatic party consent. */
public final class SharingOfferService {
	private static final SharingOfferService INSTANCE = new SharingOfferService();
	private static final int MAX_READ_ATTEMPTS = 3;
	private final SharingApiClient api = new SharingApiClient();
	private final Request request;
	private final LongSupplier clock;
	private final Supplier<String> currentSession;
	private Offer offer = Offer.disabled();
	private String session = "";
	private long retryNotBefore;
	private long refreshRevision;
	private long generation, nextPower;
	private Throwable powerBackpressure;
	private boolean requested, pending;
	private boolean retryPending, readFailed;
	private int readAttempts;
	public static SharingOfferService get() { return INSTANCE; }

	private SharingOfferService() {
		request = api::request;
		clock = System::nanoTime;
		currentSession = () -> {
			var auth = SharingAuthService.get();
			return auth.snapshot().status() == SharingAuthService.Status.SIGNED_IN ? auth.sessionToken() : "";
		};
	}

	SharingOfferService(Request request, LongSupplier clock, Supplier<String> currentSession) {
		this.request = request; this.clock = clock; this.currentSession = currentSession;
	}

	@FunctionalInterface interface Request {
		CompletableFuture<SharingHttpTransport.Response> send(String token, String path, String method, JsonObject body);
	}

	private String syncSession() {
		String token = currentSession.get();
		if (!session.equals(token)) {
			session = token; offer = Offer.disabled(); pending = false; requested = false; retryNotBefore = 0L;
			powerBackpressure = null; generation++;
			retryPending = readFailed = false; readAttempts = 0;
		}
		return token;
	}

	/**
	 * How long the backend has asked this client to wait before sending another
	 * sharing request, or zero when it has not asked.
	 *
	 * The offer screen uses this to space out activation retries. Reusing the
	 * cooldown the server already published is the point: a screen that picks
	 * its own interval is guessing, and guessing low is how a retry turns into
	 * a poll against a backend that has just said it is out of capacity.
	 */
	public long sharingCooldownMillis() {
		return api.retryAfterMillis(SharingAuthService.get().sessionToken());
	}

	public synchronized Offer snapshot() {
		syncSession();
		return offer;
	}

	public synchronized String statusMessage() {
		syncSession();
		if (!readFailed) return "";
		return retryPending || pending ? "Could not check current offers. Waiting to retry."
			: "Could not check current offers. Reopen this popup to retry.";
	}

	/** One demand allows at most three transient read attempts; success never arms another read. */
	public synchronized void refresh() {
		String token = syncSession();
		if (token.isBlank()) return;
		long requestGeneration = generation;
		long now = clock.getAsLong();
		if (pending || requested && !retryPending || retryNotBefore != 0L && now - retryNotBefore < 0) return;
		long revision = refreshRevision;
		pending = true; requested = true; retryPending = false; readAttempts++;
		request.send(token, "offers", "GET", null).thenApply(response -> {
			api.requireSuccess(response, 200);
			return api.object(response);
		}).whenComplete((payload, error) -> {
			synchronized (this) {
				if (!syncSession().equals(token) || requestGeneration != generation) return;
				pending = false;
				if (revision != refreshRevision) {
					if (error != null) postponeFailure(error);
					return;
				}
				if (error == null) {
					try {
						offer = Offer.parse(payload);
						SharingCreditPolicy.accept(token, payload);
						readFailed = false; retryNotBefore = 0L;
					} catch (RuntimeException invalid) { error = invalid; }
				}
				if (error != null) {
					readFailed = true;
					retryPending = readAttempts < MAX_READ_ATTEMPTS && transientReadFailure(error);
					postponeFailure(error);
				}
			}
		});
	}

	private static boolean transientReadFailure(Throwable error) {
		Throwable cause = error instanceof java.util.concurrent.CompletionException && error.getCause() != null
			? error.getCause() : error;
		return !SharingRetryBackoff.isDeprecated(error) && (SharingRetryBackoff.isThrottled(error) || cause instanceof java.io.IOException
			|| cause instanceof java.util.concurrent.TimeoutException
			|| cause instanceof SharingApiClient.SharingApiException apiError && apiError.statusCode() >= 500);
	}

	private void postponeFailure(Throwable error) {
		long delay = SharingRetryBackoff.isThrottled(error)
			? Math.max(30_000, SharingRetryBackoff.retryAfterMillis(error))
			: transientReadFailure(error) ? 5_000L * Math.max(1, readAttempts) : 300_000L;
		retryNotBefore = clock.getAsLong() + TimeUnit.MILLISECONDS.toNanos(delay);
	}

	/** Backend account/policy changes invalidate any cached or in-flight offer. */
	public synchronized void invalidate() {
		syncSession();
		refreshRevision++;
		requested = false;
		retryPending = false; readAttempts = 0;
	}

	/** Opening or explicitly refreshing the offer is another one-shot request. */
	public synchronized void reload() {
		syncSession();
		if (pending) return;
		requested = false;
		retryPending = false; readAttempts = 0;
		refresh();
	}

	/**
	 * Registers a local-only party for a member who already pays.
	 *
	 * Synchronization can refresh a party the backend already knows about, but it cannot register
	 * one the backend has never seen, so a local-only party stays local-only however many times it
	 * is synchronized. The membership screen only asked for a sync once a Patreon link completed,
	 * which left it waiting on "Activating party sync" for a transition nothing was going to make.
	 *
	 * This takes the ordinary create rather than the free promotion powerParty uses, so activating
	 * a party you are already paying for does not spend a promotion allowance.
	 */
	public void activateParty(Consumer<WaypointSharingService.Result<String>> callback) {
		var service = PartySyncService.get();
		var party = service.snapshot();
		if (!party.present() || !service.onCurrentNetwork() || SharingAuthService.get().sessionToken().isBlank()) {
			callback.accept(WaypointSharingService.Result.failure("Party sync is unavailable right now. Reopen the party to retry."));
			return;
		}
		if (!party.localOnly()) {
			// Already registered; a refresh is all that is needed to pick up the new entitlement.
			service.requestImmediateSync();
			callback.accept(WaypointSharingService.Result.success(party.partyId()));
			return;
		}
		String host = party.owner();
		service.create(null, WaypointSharingService.isLocalUsername(host) ? List.of() : List.of(host), host, callback);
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
			if (error == null) service.requestImmediateSync();
			callback.accept(error == null ? WaypointSharingService.Result.success("Party powered for free.")
				: WaypointSharingService.Result.failure(SharingRetryBackoff.isThrottled(error)
					? "Sharing is temporarily busy. Wait before choosing to power this party again."
					: "Could not power this party. The promotion or your membership may have changed."));
		}));
	}

	synchronized CompletableFuture<SharingApiClient.WaypointParty> power(String token, SharingWorldContext context,
		String host, List<String> members, JsonObject folder, String partyId) {
		if (!syncSession().equals(token) || token.isBlank())
			return CompletableFuture.failedFuture(new IllegalStateException("Your account changed. Reopen the offer."));
		if (powerBackpressure != null && clock.getAsLong() - nextPower < 0)
			return CompletableFuture.failedFuture(powerBackpressure);
		long requestGeneration = generation;
		JsonObject body = SharingApiClient.contextJson(context);
		body.addProperty("host_username", host);
		body.add("members", new com.google.gson.Gson().toJsonTree(members));
		if (folder != null) body.add("folder", folder);
		if (partyId != null) body.addProperty("party_id", partyId);
		return request.send(token, "party/power-free", "POST", body).thenApply(response -> {
			synchronized (this) {
				if (!syncSession().equals(token) || requestGeneration != generation)
					throw new IllegalStateException("Your account changed. Reopen the offer.");
			}
			if (response.statusCode() != 200) api.requireSuccess(response, 201);
			return SharingApiClient.parseParty(api.object(response), response.presenceObservedAt());
		}).whenComplete((value, error) -> {
			synchronized (this) {
				if (!syncSession().equals(token) || requestGeneration != generation) return;
				if (SharingRetryBackoff.isThrottled(error)) {
					long now = clock.getAsLong();
					long delay = TimeUnit.MILLISECONDS.toNanos(Math.max(1_000, SharingRetryBackoff.retryAfterMillis(error)));
					if (powerBackpressure == null || nextPower - now < delay) nextPower = now + delay;
					powerBackpressure = error;
				} else if (clock.getAsLong() - nextPower >= 0) powerBackpressure = null;
			}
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
