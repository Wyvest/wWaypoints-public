package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService.Result;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class WaypointSendBatchTest {
	@Test void mixedBatchRetainsOnlyUndeliveredPlayers() {
		WaypointSendBatch batch = new WaypointSendBatch(3);
		assertFalse(batch.accept("PaidFriend", Result.success("Sent")));
		assertFalse(batch.accept("FreeFriend", Result.failure("Free restriction", "paid_recipient_required")));
		assertTrue(batch.accept("Offline", Result.failure("Connection failed")));
		assertEquals(List.of("FreeFriend", "Offline"), batch.pending());
		assertTrue(batch.needsMembership());
		assertEquals("1 sent · 2 remaining selected", batch.progress());
		ShareRecipientSelection selection = new ShareRecipientSelection();
		selection.add("PaidFriend", true);
		selection.add("freefriend", true);
		selection.add("Offline", true);
		selection.retain(batch.pending());
		assertEquals(List.of("freefriend", "Offline"), selection.selected());
	}

	@Test void ordinaryFailuresNeverBecomeAnUpgradePrompt() {
		WaypointSendBatch batch = new WaypointSendBatch(2);
		batch.accept("Self", Result.failure("You cannot share with yourself.", "cannot_share_with_self"));
		batch.accept("Friend", Result.failure("A paid membership is required somewhere in this error text"));
		assertFalse(batch.needsMembership());
	}

	@Test void successfulBatchClearsRetrySelection() {
		WaypointSendBatch batch = new WaypointSendBatch(1);
		assertTrue(batch.accept("Friend", Result.success("Sent")));
		assertTrue(batch.pending().isEmpty());
		assertFalse(batch.needsMembership());
		assertEquals(WaypointSharePresentation.sentNotice(false, 1), batch.notice(false));
	}
}
