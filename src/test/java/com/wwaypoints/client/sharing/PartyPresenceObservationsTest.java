package com.wwaypoints.client.sharing;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class PartyPresenceObservationsTest {
	@Test void heartbeatAgeUsesRequestStartNotReceiptOrServerClock() {
		assertEquals(Map.of("Host", 9_000L, "Guest", 10_000L),
			PartyPresenceObservations.decode("{\"Host\":1000,\"Guest\":0}", 10_000L));
	}

	@Test void absentAndInvalidProofFailsClosed() {
		for (String header : new String[]{"", "null", "[]", "broken", "{\"Guest\":1.5}",
			"{\"Guest\":9223372036854775808}"}) {
			assertTrue(PartyPresenceObservations.decode(header, 10_000L).isEmpty());
		}
		assertTrue(PartyPresenceObservations.decode("{\"Guest\":-1,\"Host\":10000,\"Other\":true}", 10_000L).isEmpty());
	}

	@Test void partyParsingCarriesProofSeparatelyFromCachedPayload() {
		var json = new com.google.gson.JsonObject();
		var proof = Map.of("Host", 9_000L);
		assertEquals(proof, SharingApiClient.parseParty(json, proof).presenceObservedAt());
		assertTrue(SharingApiClient.parseParty(json).presenceObservedAt().isEmpty());
		assertFalse(json.has("presenceObservedAt"));
	}
}
