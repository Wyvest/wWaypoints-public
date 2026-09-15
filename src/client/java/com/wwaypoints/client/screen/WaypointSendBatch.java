package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointSharingCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Tracks each backend outcome so retries keep only undelivered recipients. */
final class WaypointSendBatch {
	private final int total;
	private int completed;
	private int sent;
	private int membershipBlocked;
	private final List<String> pending = new ArrayList<>();
	private String firstFailure = "";
	private String latestReceipt = "";

	WaypointSendBatch(int total) { this.total = total; }

	static void send(com.wwaypoints.client.sharing.SharingCreditService.Plan plan, Consumer<WaypointSendBatch> callback) {
		WaypointSendBatch batch = new WaypointSendBatch(plan.size());
		com.wwaypoints.client.sharing.SharingCreditService.get().send(plan, (username, result) -> {
			if (result.successful()) batch.latestReceipt = result.value();
			if (batch.accept(username, result)) callback.accept(batch);
		});
	}

	static void send(List<Waypoint> waypoints, List<String> recipients, Consumer<WaypointSendBatch> callback) {
		WaypointSendBatch batch = new WaypointSendBatch(recipients.size());
		for (String username : recipients) {
			WaypointSharingService.get().sendOneTime(waypoints, username,
				WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE, result -> {
					if (batch.accept(username, result)) callback.accept(batch);
				});
		}
	}

	boolean accept(String username, WaypointSharingService.Result<String> result) {
		completed++;
		if (result.successful()) sent++;
		else {
			pending.add(username);
			if (needsMembership(result)) membershipBlocked++;
			if (firstFailure.isEmpty()) firstFailure = username + ": " + result.error();
		}
		return completed == total;
	}

	List<String> pending() { return List.copyOf(pending); }
	boolean allSent() { return completed == total && sent == total; }
	static boolean needsMembership(WaypointSharingService.Result<?> result) {
		return !result.successful() && ("paid_recipient_required".equals(result.errorCode())
			|| "credit_disabled".equals(result.errorCode())
			|| "credit_expired".equals(result.errorCode())
			|| "insufficient_credits".equals(result.errorCode()));
	}
	boolean needsMembership() { return membershipBlocked > 0; }
	String progress() { return sent + " sent · " + pending.size() + " remaining selected"; }
	String notice(boolean folder) {
		if (sent == total) return WaypointSharePresentation.sentNotice(folder, total)
			+ (latestReceipt.isEmpty() ? "" : " " + latestReceipt);
		return (sent > 0 ? "Sent to " + sent + " of " + total + " players. " : "") + firstFailure;
	}
}
