package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;

/** Keeps confirmed native departures authoritative while their cloud cleanup retries. */
final class NativePartyCleanup {
	private final List<Departure> departures = new ArrayList<>();
	private final List<CreateAttempt> creates = new ArrayList<>();
	private String suppressedAccount = "";

	CreateAttempt beginCreate(String account, String serverKey) {
		CreateAttempt attempt = new CreateAttempt(account, serverKey);
		creates.add(attempt);
		return attempt;
	}

	CreateAttempt beginAcceptance(String account, String serverKey, String partyId) {
		CreateAttempt attempt = beginCreate(account, serverKey);
		attempt.acceptedPartyId = partyId;
		return attempt;
	}

	boolean finishAcceptance(CreateAttempt attempt) {
		creates.remove(attempt);
		if (attempt.departure != null && !departures.contains(attempt.departure)) departures.add(attempt.departure);
		return attempt.departure == null;
	}

	void finishCreate(CreateAttempt attempt, SharingApiClient.WaypointParty party) {
		creates.remove(attempt);
		if (attempt.departure != null) {
			Departure departure = attempt.departure;
			if (party != null) {
				departure.partyId = party.partyId();
				departure.discover = false;
			}
			if (!departures.contains(departure)) departures.add(departure);
		}
	}

	void confirmed(String account, SharingWorldContext context, PartySyncService.Info party, boolean disband) {
		suppressedAccount = account;
		Departure departure = new Departure(account, context, party.localOnly() ? "" : party.partyId(), disband);
		departures.add(departure);
		for (CreateAttempt attempt : creates) {
			if (attempt.departure == null && attempt.account.equalsIgnoreCase(account)
				&& context != null && com.wwaypoints.client.hoplite.HopliteNetwork.sameNetwork(attempt.serverKey, context.serverKey())) {
				attempt.departure = new Departure(account, context, attempt.acceptedPartyId,
					attempt.acceptedPartyId.isBlank() && disband);
			}
		}
	}

	void resume(String account) {
		if (account.equalsIgnoreCase(suppressedAccount)) suppressedAccount = "";
	}

	boolean blocked(String account) {
		return !account.isBlank() && (account.equalsIgnoreCase(suppressedAccount) || pending(account));
	}

	boolean pending(String account) {
		return departures.stream().anyMatch(value -> value.account.equalsIgnoreCase(account))
			|| creates.stream().anyMatch(value -> value.departure != null && value.departure.account.equalsIgnoreCase(account));
	}

	/** Backend/reconnect or user action may resume an exhausted cleanup. */
	void request() {
		for (Departure departure : departures) if (!departure.pending && departure.retryAt == Long.MAX_VALUE) {
			departure.failures = 0;
			departure.retryAt = 0;
		}
	}

	void tick(Minecraft client, SharingApiClient api, String account, String token) {
		long now = System.currentTimeMillis();
		for (Departure departure : List.copyOf(departures)) {
			if (!departure.account.equalsIgnoreCase(account) || departure.pending || now < departure.retryAt) continue;
			if (creates.stream().anyMatch(value -> value.departure == departure)) continue;
			departure.pending = true;
			if (departure.discover) {
				if (departure.context == null) { departure.pending = false; continue; }
				api.party(token, departure.context).whenComplete((party, error) -> client.execute(() -> {
					departure.pending = false;
					departure.retryAt = System.currentTimeMillis() + 3000L;
					if (error != null) { retry(departure); return; }
					if (party == null || !com.wwaypoints.client.hoplite.HopliteNetwork.sameNetwork(departure.context.serverKey(), party.serverKey())) departures.remove(departure);
					else {
						departure.partyId = party.partyId();
						departure.discover = false;
						departure.retryAt = 0L;
						resolveHostOnlyDeparture(departure, party);
					}
				}));
			} else {
				var request = departure.disband ? api.disbandParty(token, departure.partyId) : api.leaveParty(token, departure.partyId);
				request.whenComplete((ignored, error) -> client.execute(() -> {
					if (error == null || alreadyAbsent(error)) {
						departure.pending = false;
						departures.remove(departure);
						return;
					}
					// The backend can use owner_required for both absence and denial.
					// Confirm absence without ever substituting a new party's identity.
					if (departure.context == null) { retry(departure); return; }
					api.party(token, departure.context).whenComplete((party, readError) -> client.execute(() -> {
						retry(departure);
						if (readError == null && (party == null || !departure.partyId.equals(party.partyId()))) {
							departures.remove(departure);
						} else if (readError == null) {
							resolveHostOnlyDeparture(departure, party);
						}
					}));
				}));
			}
		}
	}

	private static void resolveHostOnlyDeparture(Departure departure, SharingApiClient.WaypointParty party) {
		// A confirmed departure may precede the first cloud roster read. Only an
		// empty cloud party is safe to disband without an explicit disband command.
		if (party.members().isEmpty() && party.canCoordinate()
			&& PartySyncService.Info.logicalOwner(party, departure.account)) departure.disband = true;
	}

	private static void retry(Departure departure) {
		departure.pending = false;
		departure.failures++;
		if (departure.failures == 1 || departure.failures % 10 == 0) {
			com.wwaypoints.WaypointsMod.LOGGER.warn("Party departure cleanup is still pending (attempt {}); retrying the previous membership.", departure.failures);
		}
		departure.retryAt = departure.failures >= 5 ? Long.MAX_VALUE
			: System.currentTimeMillis() + 3000L * departure.failures;
	}

	private static boolean alreadyAbsent(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		return cause instanceof SharingApiClient.SharingApiException apiError
			&& ("party_not_found".equals(apiError.errorCode()) || "not_in_party".equals(apiError.errorCode()));
	}

	static final class CreateAttempt {
		private final String account;
		private final String serverKey;
		private Departure departure;
		private String acceptedPartyId = "";
		CreateAttempt(String account, String serverKey) { this.account = account; this.serverKey = serverKey; }
	}
	private static final class Departure {
		final String account;
		final SharingWorldContext context;
		boolean disband;
		String partyId;
		boolean discover;
		boolean pending;
		long retryAt;
		int failures;
		Departure(String account, SharingWorldContext context, String partyId, boolean disband) {
			this.account = account;
			this.context = context;
			this.partyId = partyId;
			this.disband = disband;
			this.discover = partyId == null || partyId.isBlank();
		}
	}
}
