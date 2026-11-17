package com.wwaypoints.client.sharing;

import java.util.concurrent.CompletionException;

final class SharingFailureMessages {
	static final String OUTDATED =
		"This version of wWaypoints is no longer supported. Please update to keep using sharing.";

	private SharingFailureMessages() { }

	static String message(Throwable error) {
		Throwable cause = error;
		while (cause instanceof CompletionException && cause.getCause() != null) cause = cause.getCause();
		if (cause instanceof SharingApiClient.SharingApiException api && "client_blocked".equals(api.errorCode()))
			return SharingAvailability.UNAVAILABLE_DETAIL;
		// Checked before the throttle wording. A deprecated client is not busy and
		// will not succeed by waiting, so promising it a retry in N seconds would
		// be a lie the player acts on.
		if (SharingRetryBackoff.isDeprecated(error)) return OUTDATED;
		if (SharingRetryBackoff.isThrottled(error)) return "Sharing is busy. Try again in "
			+ ((SharingRetryBackoff.retryAfterMillis(error) + 999) / 1_000) + " seconds.";
		if (cause instanceof IllegalArgumentException && cause.getMessage() != null) return cause.getMessage();
		if (cause instanceof SharingApiClient.SharingApiException apiError) {
			return switch (apiError.errorCode()) {
				case "cannot_share_with_self" -> "You cannot share with yourself.";
				case "recipient_restricted" -> "That player is not accepting sharing requests from you.";
				case "paid_recipient_required" -> "Free accounts can only send to paid Patreon members.";
				case "player_not_in_world", "member_not_in_world" -> "Player unavailable in this world. Refresh the player list and retry.";
				case "paid_plan_required" -> "Your shared folder allowance is unavailable. Free accounts can own 1 folder; paid accounts can own 10.";
				case "shared_folder_item_limit" -> SharedFolderItemLimits.ERROR;
				case "shared_folder_limit" -> "Shared folder limit reached. Free accounts can own 1 folder; paid accounts can own 10. Open Settings > Sharing to manage folders.";
				case "revision_conflict" -> "Someone else updated this folder. Syncing their latest version.";
				case "client_outdated" -> OUTDATED;
				case "owner_required" -> "Only the folder owner can do that.";
				// The backend used to answer all four of these with owner_required,
				// so a player whose presence had not registered yet, or whose party
				// had quietly expired, was told they were not the owner.
				case "party_ended" -> "That party has ended.";
				case "party_not_sponsored" -> "This party needs powering before it can be edited.";
				case "not_party_member" -> "You are no longer a member of that party.";
				case "presence_not_active" -> "Still connecting to this world. Try again in a moment.";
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
