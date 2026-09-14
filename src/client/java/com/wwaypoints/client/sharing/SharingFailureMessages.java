package com.wwaypoints.client.sharing;

import java.util.concurrent.CompletionException;

final class SharingFailureMessages {
	private SharingFailureMessages() { }

	static String message(Throwable error) {
		if (SharingRetryBackoff.isThrottled(error)) return "Sharing is busy. Try again in "
			+ ((SharingRetryBackoff.retryAfterMillis(error) + 999) / 1_000) + " seconds.";
		Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
		if (cause instanceof IllegalArgumentException && cause.getMessage() != null) return cause.getMessage();
		if (cause instanceof SharingApiClient.SharingApiException apiError) {
			return switch (apiError.errorCode()) {
				case "cannot_share_with_self" -> "You cannot share with yourself.";
				case "recipient_restricted" -> "That player is not accepting sharing requests from you.";
				case "paid_recipient_required" -> "Free accounts can only send to paid Patreon members.";
				case "player_not_in_world", "member_not_in_world" -> "That player is no longer in this world.";
				case "paid_plan_required" -> "A paid Patreon plan is required for shared folders.";
				case "shared_folder_item_limit" -> SharedFolderItemLimits.ERROR;
				case "shared_folder_limit" -> "Cloud folder limit reached (10). Open Settings > Data > Cloud to stop sharing unused folders.";
				case "revision_conflict" -> "Someone else updated this folder. Syncing their latest version.";
				case "owner_required" -> "Only the folder owner can do that.";
				case "owner_must_stop_sharing" -> "The folder owner must stop sharing instead.";
				case "member_not_found" -> "You are no longer a member of that folder.";
				case "edit_permission_required" -> "You have view-only access. Syncing the owner's folder.";
				case "already_in_party" -> "You are already in a Waypoints party.";
				case "party_full" -> "That Waypoints party is full.";
				case "invitation_not_found" -> "That request was cancelled or is no longer pending.";
				default -> "The sharing service could not complete that request.";
			};
		}
		return "Could not reach the sharing service.";
	}

}
