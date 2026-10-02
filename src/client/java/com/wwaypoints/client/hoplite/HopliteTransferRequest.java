package com.wwaypoints.client.hoplite;

import com.wwaypoints.client.sharing.WaypointSharingService;
import java.util.function.Consumer;

/** Resolves a native transfer once, including when another coordinator completes it. */
final class HopliteTransferRequest {
	final String username;
	private final long deadline;
	private final Consumer<WaypointSharingService.Result<String>> callback;
	private final String partyId, account;
	private final long generation, contextEpoch;
	private boolean finished;
	boolean confirmed;

	HopliteTransferRequest(String username, String partyId, String account, long generation, long contextEpoch,
		long deadline, Consumer<WaypointSharingService.Result<String>> callback) {
		this.username = username;
		this.partyId = partyId;
		this.account = account;
		this.generation = generation;
		this.contextEpoch = contextEpoch;
		this.deadline = deadline;
		this.callback = callback;
	}

	boolean confirm(String currentPartyId, String currentAccount, long currentGeneration, long currentContextEpoch,
		String nativeLeader, String resolvedTarget, String cloudLeader) {
		if (finished || partyId.isBlank() || !partyId.equals(currentPartyId)
			|| !account.equalsIgnoreCase(currentAccount) || generation != currentGeneration || currentContextEpoch <= contextEpoch
			|| !username.equalsIgnoreCase(nativeLeader) || resolvedTarget == null || resolvedTarget.isBlank()
			|| !resolvedTarget.equalsIgnoreCase(cloudLeader)) return false;
		succeed(username + " now leads the Hoplite party and Party Folder.");
		return true;
	}

	void succeed(String message) {
		if (finished) return;
		finished = confirmed = true;
		callback.accept(WaypointSharingService.Result.success(message));
	}

	void fail(String message) {
		if (finished) return;
		finished = true;
		callback.accept(WaypointSharingService.Result.failure(message));
	}

	boolean expired(long now) { return !finished && now >= deadline; }
}
