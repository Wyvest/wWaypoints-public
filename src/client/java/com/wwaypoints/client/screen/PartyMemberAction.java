package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.PartySyncService;

import java.util.Objects;

/** What a party leader can do to one member. The classic and OneClient windows ask first with the same words. */
enum PartyMemberAction {
	TRANSFER("Transfer", "This player will become the Party Folder owner."),
	REMOVE("Remove", "This player will lose access to the Party Folder."),
	CANCEL_INVITE("Cancel Invite", "This invitation will no longer be usable.");

	final String label;
	final String message;

	PartyMemberAction(String label, String message) {
		this.label = label;
		this.message = message;
	}

	String title(String username) { return label + ": " + username; }

	/** The party can end or change leader while the question is open; the answer then does nothing. */
	static boolean stillApplies(PartySyncService.Info asked, PartySyncService.Info current) {
		return current.owned() && Objects.equals(asked.partyId(), current.partyId())
			&& Objects.equals(asked.localFolderId(), current.localFolderId());
	}
}
