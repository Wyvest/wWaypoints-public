package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import com.wwaypoints.client.sharing.WaypointSharingService;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ShareRecipientRefreshTest {
	@Test
	void refreshesOnlyForANewRevisionAndNeverWhileHiddenOrBusy() {
		var schedule = new ShareRecipientRefresh.Schedule();
		assertFalse(schedule.ready(1, true, false), "Opening performs the initial read explicitly");
		schedule.started(1);
		for (int tick = 0; tick < 10_000; tick++) assertFalse(schedule.ready(1, true, false));
		assertTrue(schedule.ready(2, true, false));
		assertFalse(schedule.ready(2, false, false));
		assertFalse(schedule.ready(2, true, true));
		schedule.started(2);
		assertFalse(schedule.ready(2, true, false));
		assertTrue(schedule.ready(3, true, false));
	}

	@Test
	void startingAReadConsumesOnlyItsRevisionRegardlessOfSuccess() {
		var schedule = new ShareRecipientRefresh.Schedule();
		schedule.started(8);
		assertFalse(schedule.ready(8, true, false), "Failed reads do not create a retry timer");
		assertFalse(schedule.ready(9, true, true));
		assertTrue(schedule.ready(9, true, false), "An event arriving during the read is not lost");
		schedule.started(9);
		assertFalse(schedule.ready(9, true, false));
	}

	@Test void recoveredDiscoveryClearsItsWarningAndSupersededReadsStayQuiet() {
		var refresh = new ShareRecipientRefresh();
		var players = List.of(new WaypointSharingService.Player("Guest", "uuid", true, true));
		var success = WaypointSharingService.Result.success(players);
		assertTrue(refresh.finished(WaypointSharingService.Result.failure("Could not reach the sharing service.")));
		assertEquals("Could not reach the sharing service.", refresh.error());
		assertTrue(refresh.finished(success));
		assertEquals("", refresh.error());
		assertFalse(refresh.finished(ShareRecipientDiscovery.currentResult(success, 1, 2)));
		assertEquals("", refresh.error());
	}

	@Test void supersededFailureDoesNotEraseAnExistingRealWarning() {
		var refresh = new ShareRecipientRefresh();
		WaypointSharingService.Result<List<WaypointSharingService.Player>> failure = WaypointSharingService.Result.failure("Sharing is busy.");
		refresh.finished(failure);
		assertFalse(refresh.finished(ShareRecipientDiscovery.currentResult(failure, 1, 2)));
		assertEquals("Sharing is busy.", refresh.error());
	}
}
