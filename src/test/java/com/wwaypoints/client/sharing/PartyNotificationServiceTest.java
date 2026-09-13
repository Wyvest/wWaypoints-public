package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PartyNotificationServiceTest {
	@Test
	void explicitDisbandNotifiesOnceAndRetriesAcknowledgment() {
		var service = new PartyNotificationService();
		List<String> shown = new ArrayList<>();
		List<String> acknowledged = new ArrayList<>();
		var events = SharingApiClient.parsePartyNotifications(JsonParser.parseString("""
			{"notifications":[{"notification_id":"event-1","party_id":"party-1",
			"owner":"Host","kind":"host_disbanded"}]}
			""").getAsJsonObject());
		service.accept(events, shown::add, acknowledged::add);
		service.accept(events, shown::add, acknowledged::add);
		assertEquals(List.of("Host"), shown);
		assertEquals(List.of("event-1", "event-1"), acknowledged);
		assertEquals("party-1", events.get(0).partyId());
	}

	@Test
	void missingPartyAndOtherEventsDoNotClaimHostDisbanded() {
		var service = new PartyNotificationService();
		List<String> shown = new ArrayList<>();
		List<String> acknowledged = new ArrayList<>();
		service.accept(List.of(), shown::add, acknowledged::add);
		service.accept(List.of(new SharingApiClient.PartyNotification("removed", "party", "Host", "member_removed")),
			shown::add, acknowledged::add);
		assertTrue(shown.isEmpty());
		assertTrue(acknowledged.isEmpty());
		assertTrue(SharingApiClient.parsePartyNotifications(JsonParser.parseString("{\"notifications\":null}").getAsJsonObject()).isEmpty());
	}

	@Test
	void changingAccountsClearsDeliveryTracking() {
		var service = new PartyNotificationService();
		var events = List.of(new SharingApiClient.PartyNotification("event", "party", "Host", "host_disbanded"));
		List<String> shown = new ArrayList<>();
		service.accept(events, shown::add, ignored -> { });
		service.reset();
		service.accept(events, shown::add, ignored -> { });
		assertEquals(List.of("Host", "Host"), shown);
	}
	@Test
	void disbandNotificationRequestsRosterVerificationOnceWithExactPartyIdentity() {
		var service = new PartyNotificationService();
		var event = new SharingApiClient.PartyNotification("event", "departed-party", "Host", "host_disbanded");
		List<SharingApiClient.PartyNotification> observed = new ArrayList<>();
		service.accept(List.of(event), ignored -> { }, ignored -> { }, observed::add);
		service.accept(List.of(event), ignored -> { }, ignored -> { }, observed::add);
		assertEquals(List.of(event), observed);
	}

}
