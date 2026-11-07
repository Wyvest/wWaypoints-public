package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointSharingCodec;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Server quotes and receipts are authoritative; this class never invents or decrements a balance. */
public final class SharingCreditService {
	private static final class Holder {
		private static final SharingCreditService INSTANCE = new SharingCreditService();
	}
	static final String EXHAUSTED_MESSAGE = "This send failed " + OneTimeSendAttempt.MAX_ATTEMPTS
		+ " times and will not be retried. It is kept so an already delivered send is never charged again.";
	private final SharingApiClient api = new SharingApiClient();
	private final SharingRequestQueue quotes = new SharingRequestQueue(2, task -> Minecraft.getInstance().execute(task));
	// Never evict an uncertain send and silently create a new debit, including after restarting Minecraft.
	private final OneTimeSendJournal journal = new OneTimeSendJournal(
		com.wwaypoints.client.compat.LoaderPlatform.configFolder().resolve("wwaypoints-pending-sends.json"));
	private final Map<String, OneTimeSendAttempt> attempts = journal.load();
	public static SharingCreditService get() { return Holder.INSTANCE; }

	public void prepare(List<Waypoint> selection, List<String> usernames, Consumer<WaypointSharingService.Result<Plan>> callback) {
		prepare(selection, usernames, Set.of(), callback);
	}

	public void prepare(List<Waypoint> selection, List<String> usernames, Set<String> knownPatreonRecipients,
		Consumer<WaypointSharingService.Result<Plan>> callback) {
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext context = SharingContextResolver.resolve(client);
		String account = account(client);
		String token = SharingAuthService.get().sessionToken();
		if (!journal.readable()) {
			callback.accept(WaypointSharingService.Result.failure("Pending-send recovery data could not be read. Restore it before sending to avoid duplicates."));
			return;
		}
		if (context == null || token.isBlank() || account.isBlank() || selection.isEmpty() || usernames.isEmpty()) {
			callback.accept(WaypointSharingService.Result.failure("Sending is unavailable right now."));
			return;
		}
		try { api.checkCooldown(token); }
		catch (RuntimeException error) { callback.accept(failure(error, SharingAuthService.get().snapshot().paid())); return; }
		JsonObject payload = WaypointSharingCodec.snapshotSelection(WaypointsClient.waypointManager, selection,
			WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE);
		String selectionKey = selection.stream().map(Waypoint::getId).sorted().collect(java.util.stream.Collectors.joining(","));
		attempts.values().removeIf(attempt -> !attempt.attempted());
		List<OneTimeSendAttempt> planned = new ArrayList<>();
		List<CompletableFuture<?>> requests = new ArrayList<>();
		boolean senderPaid = SharingAuthService.get().snapshot().paid();
		for (String username : usernames) {
			String key = account + "\n" + context.serverKey() + "\n" + context.worldKey() + "\n" + context.dimensionKey()
				+ "\n" + selectionKey + "\n" + username.toLowerCase(Locale.ROOT);
			OneTimeSendAttempt attempt = attempts.get(key);
			if (attempt == null || !attempt.attempted()) {
				if (attempt == null && attempts.size() >= 256) {
					callback.accept(WaypointSharingService.Result.failure("Too many unresolved sends. Retry existing selections first."));
					return;
				}
				attempt = new OneTimeSendAttempt(account, context, username, SharingApiClient.oneTimeBody(context, username, payload));
				attempts.put(key, attempt);
				OneTimeSendAttempt target = attempt;
				boolean knownFree = SharingCreditPolicy.unlimited() || senderPaid || knownPatreonRecipients.stream().anyMatch(username::equalsIgnoreCase);
				requests.add(quotes.submit(() -> {
					if (!account.equals(account(client)) || !token.equals(SharingAuthService.get().sessionToken())
						|| !context.sameLocation(SharingContextResolver.resolve(client)))
						return CompletableFuture.failedFuture(new IllegalStateException("Account or world changed. Open sharing again."));
					api.checkCooldown(token);
					return target.prepareAuthorization(knownFree, () -> api.quoteOneTime(token, target.body));
				}));
			}
			planned.add(attempt);
		}
		CompletableFuture.allOf(requests.toArray(CompletableFuture[]::new)).whenComplete((ignored, error) -> client.execute(() -> {
			if (!account.equals(account(client)) || !token.equals(SharingAuthService.get().sessionToken())) {
				callback.accept(WaypointSharingService.Result.failure("Your account changed. Open sharing again."));
			} else if (error != null) callback.accept(failure(error, senderPaid));
			else callback.accept(WaypointSharingService.Result.success(new Plan(List.copyOf(planned), senderPaid, SharingCreditPolicy.enabled())));
		}));
	}

	public void send(Plan plan, BiConsumer<String, WaypointSharingService.Result<String>> callback) {
		sendNext(plan, 0, callback);
	}

	private void sendNext(Plan plan, int index, BiConsumer<String, WaypointSharingService.Result<String>> callback) {
		if (index >= plan.attempts.size()) return;
		OneTimeSendAttempt attempt = plan.attempts.get(index);
		Minecraft client = Minecraft.getInstance();
		SharingWorldContext current = SharingContextResolver.resolve(client);
		String token = SharingAuthService.get().sessionToken();
		boolean locationMatches = current != null && attempt.context.serverKey().equals(current.serverKey())
			&& attempt.context.worldKey().equals(current.worldKey()) && attempt.context.dimensionKey().equals(current.dimensionKey())
			&& (attempt.attempted() || attempt.context.sameLocation(current));
		if (!attempts.containsValue(attempt) || !attempt.account.equals(account(client)) || !locationMatches || token.isBlank() || attempt.inFlight) {
			callback.accept(attempt.username, WaypointSharingService.Result.failure("Account or world changed, or this send is already pending."));
			sendNext(plan, index + 1, callback);
			return;
		}
		if (attempt.exhausted()) {
			callback.accept(attempt.username, WaypointSharingService.Result.failure(EXHAUSTED_MESSAGE, "send_attempts_exhausted"));
			sendNext(plan, index + 1, callback);
			return;
		}
		boolean retry = attempt.attempted();
		try { attempt.recordAttempt(() -> api.checkCooldown(token)); }
		catch (RuntimeException error) {
			for (int remaining = index; remaining < plan.attempts.size(); remaining++)
				callback.accept(plan.attempts.get(remaining).username, failure(error, plan.paidSender));
			return;
		}
		if (!journal.save(attempts)) {
			// Nothing was sent and the new count was not journalled, so it must not consume an attempt.
			attempt.discardAttempt();
			callback.accept(attempt.username, WaypointSharingService.Result.failure("Could not save send recovery data. Nothing was sent."));
			sendNext(plan, index + 1, callback);
			return;
		}
		attempt.inFlight = true;
		JsonObject request = attempt.body.deepCopy();
		request.addProperty("instance_key", current.instanceKey());
		request.add("visible_players", new com.google.gson.Gson().toJsonTree(current.visiblePlayers()));
		api.sendOneTime(token, request, attempt.requestId, true, attempt.maximumCost()).whenComplete((receipt, error) -> client.execute(() -> {
			attempt.inFlight = false;
			completeAttempt(attempts, journal, attempt, retry, error);
			callback.accept(attempt.username, error == null
				? WaypointSharingService.Result.success(SharingSendFeedback.receipt(receipt, SharingAuthService.get().snapshot().paid()))
				: failure(error, SharingAuthService.get().snapshot().paid()));
			continueBatch(plan, index + 1, error, callback, () -> sendNext(plan, index + 1, callback));
		}));
	}

	static void completeAttempt(Map<String, OneTimeSendAttempt> attempts, OneTimeSendJournal journal,
		OneTimeSendAttempt attempt, boolean retry, Throwable error) {
		if (unwrap(error) instanceof SharingApiClient.SharingApiException failure && failure.locallyDeferred()) {
			// The transport can observe a new cooldown after journalling, but before sendAsync.
			attempt.discardAttempt();
			journal.save(attempts);
			return;
		}
		if (error != null && (retry || !definitiveRejection(error))) return;
		String key = attempts.entrySet().stream().filter(entry -> entry.getValue() == attempt)
			.map(Map.Entry::getKey).findFirst().orElseThrow();
		attempts.remove(key);
		if (!journal.save(attempts)) {
			// Keep the prior ID in memory as well as on disk if cleanup fails.
			attempts.put(key, attempt);
		}
	}

	static void continueBatch(Plan plan, int nextIndex, Throwable error,
		BiConsumer<String, WaypointSharingService.Result<String>> callback, Runnable next) {
		if (!SharingRetryBackoff.isThrottled(error)) {
			next.run();
			return;
		}
		// No further send is attempted or frozen until the user explicitly retries.
		for (int index = nextIndex; index < plan.attempts.size(); index++)
			callback.accept(plan.attempts.get(index).username, failure(error, plan.paidSender));
	}

	private static String account(Minecraft client) {
		return client != null && client.getUser() != null ? client.getUser().getProfileId().toString() : "";
	}

	static boolean definitiveRejection(Throwable error) {
		if (SharingRetryBackoff.isThrottled(error)) return false;
		Throwable cause = unwrap(error);
		return cause instanceof SharingApiClient.SharingApiException failure
			&& failure.statusCode() >= 400 && failure.statusCode() < 500
			&& failure.statusCode() != 408 && !"idempotency_conflict".equals(failure.errorCode());
	}

	private static Throwable unwrap(Throwable error) {
		while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
		return error;
	}

	private static <T> WaypointSharingService.Result<T> failure(Throwable error, boolean paidSender) {
		Throwable cause = unwrap(error);
		String code = cause instanceof SharingApiClient.SharingApiException failure ? failure.errorCode() : "";
		if (paidSender && (code.startsWith("credit_") || code.equals("insufficient_credits")))
			return WaypointSharingService.Result.failure("Your membership status changed. Refresh your membership and try again.", code);
		String message = switch (code) {
			case "sharing_rate_limited", "sharing_limits_unavailable" -> "Sharing is temporarily busy. Wait before retrying your saved send.";
			case "credit_disabled" -> "Sending requires an active Patreon membership for you or the recipient.";
			case "insufficient_credits" -> "Not enough credits. Patreon sends and sends to Patreon members remain free.";
			case "credit_expired" -> "The credit spending period has ended. Your balance is preserved.";
			case "credit_cost_changed" -> "The cost changed. Review a fresh quote before sending.";
			case "idempotency_conflict" -> "This send conflicts with an earlier request. No new send was authorized.";
			default -> WaypointSharingService.message(error);
		};
		return WaypointSharingService.Result.failure(message, code);
	}

	public static final class Plan {
		private final List<OneTimeSendAttempt> attempts;
		private final boolean paidSender;
		private final boolean creditsEnabled;
		Plan(List<OneTimeSendAttempt> attempts) { this(attempts, false); }
		Plan(List<OneTimeSendAttempt> attempts, boolean paidSender) { this(attempts, paidSender, true); }
		Plan(List<OneTimeSendAttempt> attempts, boolean paidSender, boolean creditsEnabled) {
			this.attempts = attempts; this.paidSender = paidSender; this.creditsEnabled = creditsEnabled;
		}
		public int size() { return attempts.size(); }
		public long cost() { return attempts.stream().mapToLong(OneTimeSendAttempt::maximumCost).sum(); }
		public boolean retrying() { return attempts.stream().anyMatch(attempt -> attempt.attempted()); }
		public boolean needsMembership() {
			if (retrying() || cost() == 0) return false;
			return !creditsEnabled || (!paidSender && (cost() > balance()
				|| attempts.stream().filter(attempt -> attempt.maximumCost() > 0)
					.anyMatch(attempt -> !attempt.quote.accepting())));
		}
		public boolean requiresConfirmation() { return !paidSender && creditsEnabled && cost() > 0; }
		public long balance() { return attempts.stream().filter(attempt -> !attempt.attempted() && attempt.quote != null)
			.mapToLong(attempt -> attempt.quote.balance()).min().orElse(0); }
		public String blockedReason() {
			if (attempts.stream().anyMatch(OneTimeSendAttempt::exhausted)) return EXHAUSTED_MESSAGE;
			if (retrying() && attempts.stream().anyMatch(attempt -> !attempt.attempted()))
				return "Retry saved recipients first; send to new recipients separately.";
			if (!creditsEnabled && attempts.stream().anyMatch(attempt -> !attempt.attempted() && attempt.maximumCost() > 0))
				return "Sending requires an active Patreon membership for you or the recipient.";
			if (attempts.stream().anyMatch(attempt -> !attempt.attempted() && attempt.maximumCost() > 0 && !attempt.quote.accepting()))
				return "Credit spending is unavailable. Your balance is preserved.";
			long newCost = attempts.stream().filter(attempt -> !attempt.attempted()).mapToLong(OneTimeSendAttempt::maximumCost).sum();
			return newCost > balance() ? "Not enough credits for all selected recipients." : "";
		}
		public String expiry() {
			if (paidSender || !creditsEnabled) return "";
			return attempts.stream().filter(attempt -> !attempt.attempted() && attempt.quote != null).map(attempt -> attempt.quote.expiresAt())
				.filter(value -> !value.isBlank()).map(java.time.Instant::parse).min(java.util.Comparator.naturalOrder())
				.map(value -> "Spend credits through " + java.time.format.DateTimeFormatter.ofPattern("MMMM d, uuuu", Locale.ENGLISH)
					.format(value.minusNanos(1).atZone(java.time.ZoneId.of("America/Toronto")).toLocalDate()) + ".").orElse("");
		}
		public String confirmation() {
			if (paidSender || !creditsEnabled) return retrying() ? "Retry saved sends?" : "Send to " + size() + " players?";
			if (retrying()) {
				long newCount = attempts.stream().filter(attempt -> !attempt.attempted()).count();
				return "Retry saved sends" + (newCount > 0 ? " and send to " + newCount + " new recipients" : "")
					+ "? Up to " + cost() + " credits authorized in total. Already delivered requests will not charge again."
					+ (newCount > 0 ? " Current balance: " + balance() + ". " + expiry() : "") + " " + blockedReason();
			}
			return "Send to " + size() + (size() == 1 ? " player" : " players") + " for " + cost() + " credits?\n"
				+ "Balance: " + balance() + " credits\n" + expiry()
				+ (blockedReason().isEmpty() ? "" : "\n" + blockedReason());
		}
	}
}
