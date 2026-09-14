package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PartyRefreshCoordinatorTest {
	@Test
	void throttledUploadReleasesExistingReadWithoutInvalidatingOrStartingRecovery() {
		var coordinator = new PartyRefreshCoordinator();
		var applied = new ArrayList<String>();
		long read = coordinator.begin();
		coordinator.complete(read, true, () -> applied.add("reconcile queued edits"));
		coordinator.afterThrottledUpload();
		assertEquals(List.of("reconcile queued edits"), applied);
		assertTrue(coordinator.accepts(read));
		coordinator.afterThrottledUpload();
		assertEquals(1, applied.size());
	}
	@Test
	void readCanCompleteDuringUploadWithoutApplyingItsSnapshotUntilAcknowledgment() {
		var coordinator = new PartyRefreshCoordinator();
		var applied = new ArrayList<String>();
		long read = coordinator.begin();
		coordinator.complete(read, true, () -> applied.add("read"));
		assertTrue(applied.isEmpty());
		applied.add("acknowledged write");
		coordinator.afterSuccessfulUpload();
		assertEquals(List.of("acknowledged write", "read"), applied);
		coordinator.afterSuccessfulUpload();
		assertEquals(2, applied.size());
	}

	@Test
	void failedUploadInvalidatesBufferedAndStillInFlightReadsBeforeRecovery() {
		var coordinator = new PartyRefreshCoordinator();
		var applied = new ArrayList<String>();
		long buffered = coordinator.begin();
		coordinator.complete(buffered, true, () -> applied.add("stale buffered read"));
		long inFlight = coordinator.begin();
		coordinator.invalidate();
		assertFalse(coordinator.accepts(inFlight));
		coordinator.complete(inFlight, false, () -> applied.add("stale network read"));
		coordinator.afterSuccessfulUpload();
		assertTrue(applied.isEmpty());
		long recovery = coordinator.begin();
		coordinator.complete(recovery, false, () -> applied.add("fresh recovery"));
		assertEquals(List.of("fresh recovery"), applied);
	}

	@Test
	void latestReadWinsAndReentrantDrainDoesNotEraseTheNextBufferedRead() {
		var coordinator = new PartyRefreshCoordinator();
		var applied = new ArrayList<String>();
		coordinator.complete(coordinator.begin(), true, () -> applied.add("old"));
		coordinator.complete(coordinator.begin(), true, () -> {
			applied.add("latest");
			coordinator.complete(coordinator.begin(), true, () -> applied.add("next"));
		});
		coordinator.afterSuccessfulUpload();
		assertEquals(List.of("latest"), applied);
		coordinator.afterSuccessfulUpload();
		assertEquals(List.of("latest", "next"), applied);
	}
}
