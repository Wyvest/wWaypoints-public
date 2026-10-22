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
}
