package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PartyPresenceRefreshTest {
	@Test void establishedCloudPartyRefreshesRosterAndCleanupWithoutReadingCloudState() {
		var reads = new Reads();
		for (int i = 0; i < 20; i++) reads.request(true, false, true, false);
		assertEquals(0, reads.full);
		assertEquals(20, reads.roster);
		assertEquals(20, reads.cleanup);
	}

	@Test void localShellAndNativeRecoveryRetainFullReadIncludingMetadata() {
		var shell = new Reads();
		shell.request(false, true, true, false);
		assertFullRecovery(shell);
		var nativeOnly = new Reads();
		nativeOnly.request(false, false, true, false);
		assertFullRecovery(nativeOnly);
	}

	@Test void pendingAcceptanceStillRecoversWhenAnOlderCloudPartyAlreadyExists() {
		var reads = new Reads();
		reads.request(true, false, true, true);
		assertFullRecovery(reads);
	}

	@Test void ordinaryNonPartyPresenceKeepsCleanupAvailableWithoutCloudRecovery() {
		var reads = new Reads();
		reads.request(false, false, false, false);
		assertEquals(0, reads.full);
		assertEquals(1, reads.roster);
		assertEquals(1, reads.cleanup);
	}

	@Test void worldOnlyChurnSkipsConfirmedRosterButPreservesCleanupAndRecovery() {
		var reads = new Reads();
		PartyPresenceRefresh.request(true, false, true, false, true,
			() -> reads.full++, () -> reads.roster++, () -> reads.cleanup++);
		assertEquals(0, reads.full);
		assertEquals(0, reads.roster);
		assertEquals(1, reads.cleanup);
		for (boolean pending : new boolean[]{false, true}) {
			var recovery = new Reads();
			PartyPresenceRefresh.request(pending, !pending, true, pending, true,
				() -> { recovery.full++; recovery.roster++; recovery.cleanup++; }, () -> recovery.roster++, () -> recovery.cleanup++);
			assertFullRecovery(recovery);
		}
	}

	private static void assertFullRecovery(Reads reads) {
		assertEquals(1, reads.full);
		assertEquals(1, reads.roster);
		assertEquals(1, reads.cleanup);
	}

	private static final class Reads {
		int full, roster, cleanup;
		void request(boolean cloud, boolean local, boolean nativeActive, boolean accepted) {
			PartyPresenceRefresh.request(cloud, local, nativeActive, accepted,
				() -> { full++; roster++; cleanup++; }, () -> roster++, () -> cleanup++);
		}
	}
}
