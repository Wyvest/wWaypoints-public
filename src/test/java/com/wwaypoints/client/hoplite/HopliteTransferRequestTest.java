package com.wwaypoints.client.hoplite;

import com.wwaypoints.client.sharing.WaypointSharingService;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HopliteTransferRequestTest {
	@Test void anotherCoordinatorCompletesTheRequestedTransferWithoutAFalseTimeoutOrLateFailure() {
		var replies = new ArrayList<WaypointSharingService.Result<String>>();
		var request = new HopliteTransferRequest("servernick", "party", "Host", 7, 3, 10_000, replies::add);
		assertFalse(request.confirm("party", "Host", 7, 4, "servernick", "Guest", "Host"));
		assertFalse(request.expired(9_999));
		assertTrue(request.confirm("party", "Host", 7, 4, "ServerNick", "Guest", "guest"));
		assertFalse(request.expired(100_000), "A successful native/cloud confirmation cannot time out later");
		request.fail("Only the party host can do that.");
		request.succeed("Late mutation acknowledgement");
		assertEquals(1, replies.size());
		assertTrue(replies.get(0).successful());
		assertTrue(request.confirmed);
	}

	@Test void bothAuthoritiesAndTheOriginalPartyAccountAndConnectionMustAgree() {
		var replies = new ArrayList<WaypointSharingService.Result<String>>();
		var request = new HopliteTransferRequest("Guest", "party", "Host", 7, 3, 10_000, replies::add);
		assertFalse(request.confirm("party", "Host", 7, 3, "Guest", "Guest", "Guest"),
			"Matching names in a cached snapshot do not prove this new native promotion reached the backend");
		assertFalse(request.confirm("party", "Host", 7, 2, "Guest", "Guest", "Guest"));
		assertFalse(request.confirm("other-party", "Host", 7, 4, "Guest", "Guest", "Guest"));
		assertFalse(request.confirm("party", "OtherAccount", 7, 4, "Guest", "Guest", "Guest"));
		assertFalse(request.confirm("party", "Host", 8, 4, "Guest", "Guest", "Guest"));
		assertFalse(request.confirm("party", "Host", 7, 4, "Host", "Guest", "Guest"));
		assertFalse(request.confirm("party", "Host", 7, 4, "Guest", "Guest", "Host"));
		assertFalse(request.confirm("party", "Host", 7, 4, "Guest", "", ""));
		assertTrue(replies.isEmpty());
		assertFalse(request.confirmed);
	}

	@Test void timeoutAndCancellationRemainFailuresAndCannotBeReversedByLateEvidence() {
		var replies = new ArrayList<WaypointSharingService.Result<String>>();
		var request = new HopliteTransferRequest("Guest", "party", "Host", 7, 3, 10_000, replies::add);
		assertTrue(request.expired(10_000));
		request.fail("Transfer not confirmed");
		assertFalse(request.confirm("party", "Host", 7, 4, "Guest", "Guest", "Guest"));
		assertFalse(request.expired(10_001));
		assertEquals(1, replies.size());
		assertFalse(replies.get(0).successful());
		assertFalse(request.confirmed);
	}

	@Test void localShellCannotMasqueradeAsAnAuthoritativeCloudConfirmation() {
		var replies = new ArrayList<WaypointSharingService.Result<String>>();
		var request = new HopliteTransferRequest("Guest", "", "Host", 7, 3, 10_000, replies::add);
		assertFalse(request.confirm("", "Host", 7, 4, "Guest", "Guest", "Guest"));
		assertTrue(replies.isEmpty());
	}
}
