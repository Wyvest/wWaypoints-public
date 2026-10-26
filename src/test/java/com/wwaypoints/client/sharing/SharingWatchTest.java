package com.wwaypoints.client.sharing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The names the client asked the backend to watch: what is sent, when, and when it counts as held. */
class SharingWatchTest {
	private static SharingWatch connected(String... names) {
		SharingWatch watch = new SharingWatch();
		watch.connected(true);
		watch.want(List.of(names));
		return watch;
	}

	private static JsonObject frame(String text) { return JsonParser.parseString(text).getAsJsonObject(); }

	@Test void namesAreLowerCasedSortedAndDeduplicated() {
		SharingWatch watch = connected("Bob", "alice", "BOB");
		JsonObject sent = frame(watch.next(0));
		assertEquals("watch", sent.get("type").getAsString());
		assertEquals("[\"alice\",\"bob\"]", sent.get("names").toString());
	}

	@Test void aNameTheBackendWouldRefuseTheWholeListForIsDroppedHere() {
		SharingWatch watch = connected("Bob", "not a name", "waytoolongforaminecraftname", "", "bad-dash");
		assertEquals("[\"bob\"]", frame(watch.next(0)).get("names").toString());
	}

	@Test void aListLongerThanTheBackendTakesIsCut() {
		List<String> many = new ArrayList<>();
		for (int i = 0; i < SharingWatch.MAX_NAMES + 20; i++) many.add("p" + i);
		SharingWatch watch = new SharingWatch();
		watch.connected(true);
		watch.want(many);
		assertEquals(SharingWatch.MAX_NAMES, frame(watch.next(0)).get("names").getAsJsonArray().size());
	}

	@Test void nothingIsSentWithoutTheFeature() {
		SharingWatch watch = new SharingWatch();
		watch.connected(false);
		watch.want(List.of("bob"));
		assertNull(watch.next(0));
		assertFalse(watch.active());
	}

	@Test void aFreshConnectionStartsEmptyAndSendsNothingForAnEmptyWatch() {
		SharingWatch watch = connected();
		assertNull(watch.next(0), "the backend already holds an empty watch");
		assertTrue(watch.active());
	}

	@Test void theWatchIsActiveOnlyOnceTheBackendHasConfirmedExactlyTheWantedNames() {
		SharingWatch watch = connected("bob");
		assertFalse(watch.active());
		long seq = frame(watch.next(0)).get("seq").getAsLong();
		assertFalse(watch.active(), "sent is not held");
		assertTrue(watch.answer(seq, true, 0, 0, 10), "a confirmed list asks for one more read");
		assertTrue(watch.active());
		watch.want(List.of("bob", "carol"));
		assertFalse(watch.active(), "a changed wish is not held until it is confirmed");
		assertNotNull(watch.next(20));
	}

	@Test void onlyOneFrameIsInFlightAndOnlyItsAnswerCounts() {
		SharingWatch watch = connected("bob");
		long first = frame(watch.next(0)).get("seq").getAsLong();
		watch.want(List.of("carol"));
		assertNull(watch.next(1), "wait for the answer before sending the next list");
		assertFalse(watch.answer(first + 5, true, 0, 0, 2), "an answer to another frame is ignored");
		assertFalse(watch.active());
		assertTrue(watch.answer(first, true, 0, 0, 3));
		assertFalse(watch.active(), "the confirmed list is the old one");
		assertEquals("[\"carol\"]", frame(watch.next(4)).get("names").toString());
	}

	@Test void aBusyAnswerWaitsForTheTimeTheBackendNamed() {
		SharingWatch watch = connected("bob");
		long seq = frame(watch.next(0)).get("seq").getAsLong();
		assertFalse(watch.answer(seq, false, 429, 2_500, 100));
		assertNull(watch.next(2_599));
		assertNotNull(watch.next(2_600));
	}

	@Test void aRefusalIsNotRetriedInALoop() {
		SharingWatch watch = connected("bob");
		long seq = frame(watch.next(0)).get("seq").getAsLong();
		watch.answer(seq, false, 400, 0, 100);
		assertNull(watch.next(30_000));
		assertFalse(watch.active(), "the client keeps its older behaviour while the watch is not held");
		assertNotNull(watch.next(60_100));
	}

	@Test void anAnswerThatNeverComesIsSentAgainLater() {
		SharingWatch watch = connected("bob");
		watch.next(0);
		watch.expire(9_999);
		assertNull(watch.next(10_000), "still waiting");
		watch.expire(10_000);
		assertNull(watch.next(10_001), "backing off");
		assertNotNull(watch.next(15_000));
	}

	@Test void aFailedWriteIsSentAgainLater() {
		SharingWatch watch = connected("bob");
		watch.next(0);
		watch.sendFailed(50);
		assertNull(watch.next(100));
		assertNotNull(watch.next(5_050));
	}

	@Test void aNewConnectionForgetsWhatTheOldOneHeld() {
		SharingWatch watch = connected("bob");
		watch.answer(frame(watch.next(0)).get("seq").getAsLong(), true, 0, 0, 1);
		assertTrue(watch.active());
		watch.reset();
		assertFalse(watch.active());
		watch.connected(true);
		assertFalse(watch.active(), "the new connection holds an empty watch");
		assertNotNull(watch.next(10), "so the names are sent again");
	}
}
