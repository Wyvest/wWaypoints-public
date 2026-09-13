package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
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
}
