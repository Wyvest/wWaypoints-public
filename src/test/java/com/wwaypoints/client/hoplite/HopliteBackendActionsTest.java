package com.wwaypoints.client.hoplite;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HopliteBackendActionsTest {
	@Test void successfulInvitationNeverExpiresAndPresenceDoesNotResendIt() {
		var actions = new HopliteBackendActions();
		actions.select("same native and cloud membership", 1);
		String invite = HopliteBackendActions.inviteKey("Guest");
		assertTrue(actions.begin(invite, 1_000));
		actions.finished(invite, actions.ticket(invite), true, false, 1_001, 60_000);
		for (int tick = 0; tick < 10_000; tick++) assertFalse(actions.begin(invite, 10_000_000L + tick));
		actions.select("same native and cloud membership", 2);
		assertFalse(actions.begin(invite, 20_000_000L));
		assertTrue(actions.unavailableInvitees(20_000_000L).contains("guest"));
		actions.forgetInvite("Guest");
		assertTrue(actions.begin(invite, 20_000_001L), "A confirmed new native join can create a new invitation");
	}

	@Test void failedMembershipWritesHaveThreeAttemptsPerState() {
		for (String key : new String[]{"create", "transfer:host", "remove:guest", "accept:invitation", "invite:guest"}) {
			var actions = new HopliteBackendActions();
			actions.select("membership", 1);
			for (int attempt = 1; attempt <= HopliteBackendActions.MAX_ATTEMPTS; attempt++) {
				long now = attempt * 10_000L;
				assertTrue(actions.begin(key, now));
				assertFalse(actions.begin(key, now), "An in-flight write is coalesced");
				actions.finished(key, actions.ticket(key), false, true, now, 10_000);
				assertFalse(actions.begin(key, now + 9_999));
			}
			assertFalse(actions.begin(key, Long.MAX_VALUE), "Elapsed time cannot restart an exhausted operation");
			actions.select("new membership event", 1);
			assertTrue(actions.begin(key, Long.MAX_VALUE));
		}
	}

	@Test void conflictWaitsForAnActualAvailabilityChange() {
		var actions = new HopliteBackendActions();
		actions.select("membership", 1);
		assertTrue(actions.begin("invite:blocked", 1_000));
		actions.finished("invite:blocked", actions.ticket("invite:blocked"), false, false, 1_000, 0);
		assertFalse(actions.begin("invite:blocked", 1_000_000));
		assertTrue(actions.begin("invite:other", 1_000_000), "A blocked member cannot starve another invite");
		actions.select("membership", 2);
		assertTrue(actions.begin("invite:blocked", 1_000_001));
	}

	@Test void availabilityEventDuringFailureIsRetainedWithoutDroppingTheCooldown() {
		var actions = new HopliteBackendActions();
		actions.select("membership", 1);
		assertTrue(actions.begin("invite:guest", 1_000));
		actions.select("membership", 2);
		assertFalse(actions.begin("invite:guest", 1_001));
		actions.finished("invite:guest", actions.ticket("invite:guest"), false, false, 2_000, 10_000);
		assertFalse(actions.begin("invite:guest", 11_999));
		assertTrue(actions.begin("invite:guest", 12_000));
	}

	@Test void newLifecycleClearsSettledActions() {
		var actions = new HopliteBackendActions();
		actions.select("membership", 1);
		actions.settled("invite:guest");
		assertFalse(actions.begin("invite:guest", 100));
		actions.clear();
		actions.select("membership", 1);
		assertTrue(actions.begin("invite:guest", 101));
	}

	@Test void staleCompletionCannotSettleANewerSameKeyAfterRosterChange() {
		var actions = new HopliteBackendActions();
		actions.select("old roster", 1);
		assertTrue(actions.begin("invite:guest", 1_000));
		long oldTicket = actions.ticket("invite:guest");
		actions.select("new roster", 1);
		assertTrue(actions.begin("invite:guest", 1_001));
		long newTicket = actions.ticket("invite:guest");
		assertNotEquals(oldTicket, newTicket);
		assertFalse(actions.finished("invite:guest", oldTicket, true, false, 1_002, 0));
		assertFalse(actions.begin("invite:guest", 1_003), "New request remains pending");
		assertTrue(actions.finished("invite:guest", newTicket, false, true, 1_004, 100));
		assertTrue(actions.begin("invite:guest", 1_104));
	}

	@Test void staleFailureCannotUndoAUserCompletedInvitation() {
		var actions = new HopliteBackendActions();
		actions.select("roster", 1);
		assertTrue(actions.begin("invite:guest", 1_000));
		long oldTicket = actions.ticket("invite:guest");
		actions.settled("invite:guest");
		assertFalse(actions.finished("invite:guest", oldTicket, false, true, 1_001, 0));
		assertFalse(actions.begin("invite:guest", 2_000));
	}
}
