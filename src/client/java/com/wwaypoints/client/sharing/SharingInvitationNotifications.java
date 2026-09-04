package com.wwaypoints.client.sharing;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class SharingInvitationNotifications {
	private SharingInvitationNotifications() {
	}

	static List<WaypointSharingService.Invitation> markNewIncoming(
		List<WaypointSharingService.Invitation> pending,
		Set<String> notifiedIds,
		long nowEpochMs
	) {
		if (pending == null || pending.isEmpty() || notifiedIds == null) return List.of();
		List<WaypointSharingService.Invitation> fresh = new ArrayList<>();
		for (WaypointSharingService.Invitation invitation : pending) {
			if (invitation == null || !invitation.incoming() || invitation.expired(nowEpochMs)) continue;
			String key = invitation.type().apiName() + "\u0000" + invitation.id();
			if (notifiedIds.add(key)) fresh.add(invitation);
		}
		return List.copyOf(fresh);
	}
}
