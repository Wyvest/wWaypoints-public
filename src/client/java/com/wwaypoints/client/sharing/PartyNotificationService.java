package com.wwaypoints.client.sharing;

import net.minecraft.client.Minecraft;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Delivers explicit backend events; disappearance of a party is not proof of disbanding. */
final class PartyNotificationService {
	private final SharingApiClient api = new SharingApiClient();
	private final Set<String> displayed = new LinkedHashSet<>();
	private String sessionToken = "";
	private final PushRefreshSchedule refreshes = new PushRefreshSchedule();
	private boolean pending;

	void reset() {
		sessionToken = "";
		refreshes.reset();
		refreshes.request(1);
		pending = false;
		displayed.clear();
	}

	void requestSync() {
		refreshes.request(1);
	}

	void tick(Minecraft client, String token) {
		if (!token.equals(sessionToken)) {
			reset();
			sessionToken = token;
		}
		long now = System.currentTimeMillis();
		PushRefreshSchedule.Ticket read = pending ? null : refreshes.begin(now);
		if (read == null) return;
		pending = true;
		api.partyNotifications(token).whenComplete((notifications, error) -> client.execute(() -> {
			if (!token.equals(sessionToken)) return;
			pending = false;
			refreshes.complete(read, error != null, System.currentTimeMillis(), SharingRetryBackoff.retryAfterMillis(error));
			if (error != null) return;
			accept(notifications, SharingToastService::partyDisbanded,
				id -> api.acknowledgePartyNotification(token, id).exceptionally(ignored -> null),
				notification -> com.wwaypoints.client.hoplite.HoplitePartyIntegration.folderUnavailable(notification.partyId(), notification.owner()));
		}));
	}

	void accept(List<SharingApiClient.PartyNotification> notifications, Consumer<String> show, Consumer<String> acknowledge) {
		accept(notifications, show, acknowledge, ignored -> { });
	}

	void accept(List<SharingApiClient.PartyNotification> notifications, Consumer<String> show, Consumer<String> acknowledge,
		Consumer<SharingApiClient.PartyNotification> observe) {
		for (var notification : notifications) {
			if (!"host_disbanded".equals(notification.kind()) || notification.notificationId().isBlank()) continue;
			if (displayed.add(notification.notificationId())) {
				observe.accept(notification);
				show.accept(notification.owner().isBlank() ? "The host" : notification.owner());
				if (displayed.size() > 256) displayed.remove(displayed.iterator().next());
			}
			// A later pushed invalidation/reconnect can retry acknowledgement without repeating the toast.
			acknowledge.accept(notification.notificationId());
		}
	}
}
