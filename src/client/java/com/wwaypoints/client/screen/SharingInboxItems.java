package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService.Invitation;

import java.util.Comparator;
import java.util.List;

/** The rows of an open Sharing Requests window, shared by the classic and OneClient versions. */
final class SharingInboxItems {
	private List<Invitation> items = List.of();

	List<Invitation> items() { return items; }

	/** Takes the service's live requests, incoming first. Returns whether the rows changed. */
	boolean update(List<Invitation> live) {
		List<Invitation> next = live.stream().sorted(Comparator.comparing(Invitation::incoming).reversed()).toList();
		boolean changed = !next.equals(items);
		// Adopting an equal list too keeps the next comparison to identity checks.
		items = next;
		return changed;
	}
}
