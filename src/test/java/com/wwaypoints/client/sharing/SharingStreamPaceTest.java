package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SharingStreamPaceTest {
	private static SharingStreamPace parse(String json, SharingStreamPace current) {
		return SharingStreamPace.parse(JsonParser.parseString(json), current);
	}

	@Test void readsTheBackendsValues() {
		assertEquals(new SharingStreamPace(15_000L, 8_000L, 20_000L),
			parse("{\"level\":1,\"presence_ms\":15000,\"read_ms\":8000,\"reconnect_ms\":20000}", SharingStreamPace.DEFAULT));
	}

	@Test void aServerCannotMakeTheClientFloodOrGoSilent() {
		var extreme = parse("{\"presence_ms\":0,\"read_ms\":-5,\"reconnect_ms\":99999999999}", SharingStreamPace.DEFAULT);
		assertEquals(1_000L, extreme.presenceMillis());
		assertEquals(1_000L, extreme.readMillis());
		assertEquals(120_000L, extreme.reconnectMillis());
	}

	@Test void missingOrMalformedFieldsKeepWhatWasAlreadyAsked() {
		var current = new SharingStreamPace(45_000L, 20_000L, 60_000L);
		assertSame(current, SharingStreamPace.parse(null, current));
		assertSame(current, parse("[]", current));
		assertSame(current, parse("\"fast\"", current));
		assertEquals(current, parse("{}", current));
		assertEquals(new SharingStreamPace(9_000L, 20_000L, 60_000L), parse("{\"presence_ms\":9000,\"read_ms\":\"soon\"}", current));
	}

	@Test void theDefaultsAreWhatAnIdleBackendAsksFor() {
		assertEquals(5_000L, SharingStreamPace.DEFAULT.presenceMillis());
		assertEquals(3_000L, SharingStreamPace.DEFAULT.readMillis());
		assertEquals(5_000L, SharingStreamPace.DEFAULT.reconnectMillis());
	}

	@Test void theNewerFieldsAreReadClampedAndOptional() {
		var asked = parse("{\"discovery_ms\":9000,\"upload_ms\":2000,\"retry_ms\":4000}", SharingStreamPace.DEFAULT);
		assertEquals(9_000L, asked.discoveryMillis());
		assertEquals(2_000L, asked.uploadMillis());
		assertEquals(4_000L, asked.retryMillis());
		// The three original fields are untouched by a frame that omits them.
		assertEquals(SharingStreamPace.DEFAULT.presenceMillis(), asked.presenceMillis());
		var extreme = parse("{\"discovery_ms\":1,\"upload_ms\":1,\"retry_ms\":99999999}", SharingStreamPace.DEFAULT);
		assertEquals(1_000L, extreme.discoveryMillis());
		assertEquals(SharingStreamPace.DEFAULT.uploadMillis(), extreme.uploadMillis(), "an edit may not be made to wait less than it always has");
		assertEquals(300_000L, extreme.retryMillis());
		assertEquals(30_000L, parse("{\"upload_ms\":99999999}", SharingStreamPace.DEFAULT).uploadMillis(), "an edit must not wait long enough to be lost");
	}

	@Test void aFieldTheClientDoesNotKnowIsIgnored() {
		var asked = parse("{\"presence_ms\":9000,\"some_future_ms\":1,\"features\":{\"x\":true}}", SharingStreamPace.DEFAULT);
		assertEquals(9_000L, asked.presenceMillis());
	}

	@Test void theDefaultsEqualWhatTheClientDidBeforeTheBackendCouldAsk() {
		assertEquals(3_000L, SharingStreamPace.DEFAULT.discoveryMillis());
		assertEquals(350L, SharingStreamPace.DEFAULT.uploadMillis());
		assertEquals(1_000L, SharingStreamPace.DEFAULT.retryMillis());
	}

	@Test void theSharedPaceIsPublishedAndResetForANewAccount() {
		try {
			SharingStreamPace.publish(new SharingStreamPace(1_000, 1_000, 1_000, 8_000, 2_000, 4_000));
			assertEquals(8_000L, SharingStreamPace.current().discoveryMillis());
			SharingStreamPace.reset();
			assertEquals(SharingStreamPace.DEFAULT, SharingStreamPace.current());
		} finally {
			SharingStreamPace.reset();
		}
	}
}
