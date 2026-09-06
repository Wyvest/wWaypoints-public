package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShareRecipientSelectionTest {
	@Test
	void exactRecipientDoesNotRequireAnyLocalSuggestions() {
		ShareRecipientSelection selection = new ShareRecipientSelection();
		assertTrue(selection.add("  My_Friend  ", true));
		assertEquals(List.of("My_Friend"), selection.selected());
		assertEquals(List.of("My_Friend"), selection.candidates(""));
		selection.setAvailable(List.of());
		assertEquals(List.of("My_Friend"), selection.selected());
	}

	@Test
	void casingDoesNotDuplicateInvitesOrLocalSuggestions() {
		ShareRecipientSelection selection = new ShareRecipientSelection();
		selection.add("Friend", true);
		selection.add("FRIEND", true);
		selection.setAvailable(List.of("friend", "Another"));
		assertEquals(List.of("Friend"), selection.selected());
		assertEquals(List.of("Friend", "Another"), selection.candidates(""));
		selection.toggle("fRiEnD", true);
		assertTrue(selection.selected().isEmpty());
	}

	@Test
	void singleInviteReplacesSelectionButInvalidInputPreservesIt() {
		ShareRecipientSelection selection = new ShareRecipientSelection();
		selection.add("First", false);
		selection.add("Second", false);
		assertEquals(List.of("Second"), selection.selected());
		assertFalse(selection.add("Not a username", false));
		assertEquals(List.of("Second"), selection.selected());
	}

	@Test
	void filteringIsLocalAndDoesNotChangeSelectedRecipients() {
		ShareRecipientSelection selection = new ShareRecipientSelection();
		selection.add("Manual", true);
		selection.setAvailable(List.of("Alice", "Bob", "ALICE"));
		assertEquals(List.of("Alice"), selection.candidates(" ALI "));
		assertEquals(List.of(), selection.candidates("missing"));
		assertEquals(List.of("Manual"), selection.selected());
	}

	@Test
	void usernameInputAcceptsOnlyOneExactMinecraftName() {
		assertTrue(ShareRecipientSelection.validUsername("Player_123"));
		assertFalse(ShareRecipientSelection.validUsername(""));
		assertFalse(ShareRecipientSelection.validUsername("Player1,Player2"));
		assertFalse(ShareRecipientSelection.validUsername("MoreThanSixteenChr"));
		assertFalse(ShareRecipientSelection.validUsername("Player*"));
	}
}
