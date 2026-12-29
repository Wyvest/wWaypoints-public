package com.wwaypoints.client.sharing;

import java.util.concurrent.CompletionException;

/** Party-specific backend failures shared by mutation callbacks. */
final class PartyFailureMessages {
	private PartyFailureMessages() { }
	static String message(Throwable error) {
		if (SharingRetryBackoff.isThrottled(error)) return SharingFailureMessages.message(error);
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		if (cause instanceof SharingApiClient.SharingApiException apiError) {
			return switch (apiError.errorCode()) {
				case "paid_plan_required" -> "A paid Patreon plan is required to host a Party Folder.";
				case "already_in_party" -> "That player already belongs to a Party Folder.";
				case "party_full" -> "This Party Folder is full.";
				case "player_not_in_world", "member_not_in_world" -> "That player is not in your current world.";
				case "player_not_on_server", "member_not_on_server" -> "That username is not signed in to sharing on this server.";
				case "edit_permission_required" -> "Your party access is view only. Refreshing permissions.";
				case "member_not_found" -> "That player is no longer in the party.";
				case "owner_required" -> "Only the party host can do that.";
				case "party_context_changed" -> "The party moved worlds; syncing the new lobby.";
				default -> "The Party Folder service could not complete that request.";
			};
		}
		return "Could not reach the Party Folder service.";
	}

	/** The backend's error code, or "" when the failure did not carry one. */
	static String errorCode(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		return cause instanceof SharingApiClient.SharingApiException apiError && apiError.errorCode() != null
			? apiError.errorCode() : "";
	}

	/** Whether the backend itself turned a write down. After a timeout (408) it may still have happened. */
	static boolean refused(Throwable error) {
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		return cause instanceof SharingApiClient.SharingApiException apiError
			&& apiError.statusCode() >= 400 && apiError.statusCode() < 500 && apiError.statusCode() != 408;
	}
}
