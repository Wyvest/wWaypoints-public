package com.wwaypoints.client.hoplite;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HopliteChatCommandErrorsTest {
	private static final String HEADER = "Unknown or incomplete command. See below for error";

	@Test
	void hidesBothLinesOfTheInternalPartyListFailure() {
		var errors = new HopliteChatCommandErrors();
		errors.expect("pl 1");
		assertTrue(errors.accept(HEADER, false, false));
		assertFalse(errors.failed());
		assertTrue(errors.accept("\u00a7cpl 1\u00a7o<--[HERE]", false, false));
		assertTrue(errors.failed());
	}

	@Test
	void handlesCombinedFailureAndLaterFriendListPages() {
		var errors = new HopliteChatCommandErrors();
		errors.expect("fl 2");
		assertTrue(errors.accept(HEADER + "\n/fl 2 <--[HERE]", false, false));
		assertTrue(errors.failed());
	}

	@Test
	void recognizesTranslatedVanillaHeadingAndContext() {
		var errors = new HopliteChatCommandErrors();
		errors.expect("pl 1");
		assertTrue(errors.accept("Unbekannter oder unvollständiger Befehl", true, false));
		assertTrue(errors.accept("pl 1<--[HIER]", false, true));
		assertTrue(errors.failed());
	}

	@Test
	void leavesOtherCommandsAndUnrelatedMessagesVisible() {
		var errors = new HopliteChatCommandErrors();
		assertFalse(errors.accept(HEADER, true, false));
		errors.expect("pl 1");
		assertFalse(errors.accept("warp 1<--[HERE]", false, true));
		assertFalse(errors.accept("pl 2<--[HERE]", false, false));
		assertFalse(errors.accept("pl 10<--[HIER]", false, true));
		assertFalse(errors.accept("Party members cannot use that command", false, false));
		assertFalse(errors.failed());
	}

	@Test
	void interveningPlayerCommandAndFinishedScanReleaseSuppression() {
		var errors = new HopliteChatCommandErrors();
		errors.expect("pl 1");
		errors.cancel();
		assertFalse(errors.accept(HEADER, true, false));
		assertFalse(errors.accept("pl 1<--[HERE]", false, true));
		assertFalse(errors.failed());
	}
}
