package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class PartyTimingDiagnosticsTest {
	@Test
	void liveToggleControlsExistingDiagnosticsAndSuppressesPendingAcknowledgements() {
		var enabled = new AtomicBoolean(false);
		var diagnostics = new PartyTimingDiagnostics(enabled::get);
		JsonObject folder = new JsonObject();
		assertSame(folder, diagnostics.begin(folder).folder());
		enabled.set(true);
		var upload = diagnostics.begin(folder);
		assertNotNull(upload.stamp());
		enabled.set(false);
		assertSame(folder, diagnostics.begin(folder).folder());
		assertDoesNotThrow(() -> diagnostics.acknowledged(null, upload, 100, 1));
		var stamp = new PartyTimingDiagnostics(true).begin(folder).stamp();
		assertNull(diagnostics.received(stamp, 2, stamp.sentAtMs() + 50));
		enabled.set(true);
		assertNotNull(diagnostics.received(stamp, 2, stamp.sentAtMs() + 50));
	}

	@Test
	void disabledInstrumentationLeavesPayloadUntouched() {
		JsonObject folder = new JsonObject();
		var upload = new PartyTimingDiagnostics(false).begin(folder);
		assertSame(folder, upload.folder());
		assertNull(upload.stamp());
		assertTrue(folder.entrySet().isEmpty());
	}

	@Test
	void wireStampIsRemovedBeforeApiSnapshotHashingAndImport() {
		JsonObject folder = new JsonObject();
		folder.addProperty("schema", "wwaypoints.dimension");
		var upload = new PartyTimingDiagnostics(true).begin(folder);
		assertFalse(folder.has(PartyTimingDiagnostics.FIELD));
		assertTrue(upload.folder().has(PartyTimingDiagnostics.FIELD));
		JsonObject response = new JsonObject();
		response.add("folder", upload.folder());
		var party = SharingApiClient.parseParty(response);
		assertEquals(upload.stamp(), party.timing());
		assertEquals(folder, party.folder());
	}

	@Test
	void recipientReportsApplicationOnceAndSuppressesSenderEcho() {
		var sender = new PartyTimingDiagnostics(true);
		var recipient = new PartyTimingDiagnostics(true);
		var stamp = sender.begin(new JsonObject(), 1700).stamp();
		assertNull(sender.received(stamp, 4, stamp.sentAtMs() + 230));
		assertEquals("r4 recipient applied: ~1930 ms (change to apply: 1700 queued + ~230 delivery; clock-based)",
			recipient.received(stamp, 4, stamp.sentAtMs() + 230));
		assertNull(recipient.received(stamp, 4, stamp.sentAtMs() + 240));
		assertNull(new PartyTimingDiagnostics(false).received(stamp, 4, stamp.sentAtMs() + 230));
	}

	@Test
	void oldSnapshotsAndInvalidClockMeasurementsAreNotReportedAsLatency() {
		var stamp = new PartyTimingDiagnostics(true).begin(new JsonObject()).stamp();
		assertNull(new PartyTimingDiagnostics(true).received(stamp, 1, stamp.sentAtMs() + 60_001));
		assertEquals("r1 recipient applied: timing unavailable (clocks differ)",
			new PartyTimingDiagnostics(true).received(stamp, 1, stamp.sentAtMs() - 1));
	}

	@Test
	void malformedMetadataCannotBreakPartyParsingOrEnterSnapshot() {
		for (String json : new String[]{"null", "[]", "1", "{}", "{\"origin\":\"invalid\"}"}) {
			JsonObject response = com.google.gson.JsonParser.parseString(
				"{\"folder\":{\"_party_timing\":" + json + "}}").getAsJsonObject();
			var party = SharingApiClient.parseParty(response);
			assertNull(party.timing());
			assertFalse(party.folder().has(PartyTimingDiagnostics.FIELD));
		}
	}
}
