package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import com.wwaypoints.client.sharing.WaypointSharingService;
import static org.junit.jupiter.api.Assertions.*;

class ShareRecipientDiscoveryTest {
	@Test void individualSendsAndNormalInvitationsStayWorldScopedOnHoplite() {
		assertFalse(ShareRecipientDiscovery.Scope.WORLD.network(true));
		assertFalse(ShareRecipientDiscovery.Scope.WORLD.network(false));
	}

	@Test void onlyHoplitePartyInvitationsUseNetworkDiscovery() {
		assertTrue(ShareRecipientDiscovery.Scope.PARTY.network(true));
		assertFalse(ShareRecipientDiscovery.Scope.PARTY.network(false));
	}

	@Test void obsoleteFailuresAreQuietAndObsoleteSuccessesCannotReplaceTheList() {
		var failure = WaypointSharingService.Result.failure("Could not reach the sharing service.");
		var success = WaypointSharingService.Result.success(java.util.List.of("OldGuest"));
		assertTrue(ShareRecipientDiscovery.superseded(ShareRecipientDiscovery.currentResult(failure, 4, 5)));
		var obsolete = ShareRecipientDiscovery.currentResult(success, 4, 5);
		assertTrue(ShareRecipientDiscovery.superseded(obsolete));
		assertNull(obsolete.value());
		assertEquals("", obsolete.error());
	}

	@Test void currentResultsPreserveBothPlayersAndRealFailures() {
		var success = WaypointSharingService.Result.success(java.util.List.of("Guest"));
		var failure = WaypointSharingService.Result.failure("Sharing is busy.");
		assertSame(success, ShareRecipientDiscovery.currentResult(success, 5, 5));
		assertSame(failure, ShareRecipientDiscovery.currentResult(failure, 5, 5));
	}
}
