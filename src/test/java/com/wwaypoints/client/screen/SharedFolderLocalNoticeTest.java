package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharedFolderLocalNoticeTest {
	private SharedFolderLocalNotice notice(SharedFolderLocalNotice.Reason reason, boolean owner) {
		return new SharedFolderLocalNotice("Community mines", "SampleOwner", reason, owner, "Maintenance and policy review");
	}

	@Test void membershipAndTrialReasonsRemainDistinct() {
		var member = notice(SharedFolderLocalNotice.Reason.MEMBER_ACCESS_ENDED, true);
		var trial = notice(SharedFolderLocalNotice.Reason.TRIAL_ENDED, true);
		assertTrue(member.paragraphs().get(0).contains("Your paid Patreon Sharing access"));
		assertEquals("The free trial for shared folders has expired.", trial.paragraphs().get(0));
		assertTrue(member.showAccessAction()); assertTrue(trial.showAccessAction());
	}

	@Test void recipientDoesNotBlameTheirOwnMembershipOrOfferAFalseRecoveryAction() {
		var recipient = notice(SharedFolderLocalNotice.Reason.MEMBER_ACCESS_ENDED, false);
		assertTrue(recipient.paragraphs().get(0).startsWith("SampleOwner"));
		assertFalse(recipient.showAccessAction());
		assertTrue(recipient.paragraphs().get(2).contains("new invitation"));
	}

	@Test void adminRestrictionIncludesReasonAndCannotBeBypassedWithPatreon() {
		var admin = notice(SharedFolderLocalNotice.Reason.ADMIN_DISABLED, true);
		assertEquals("Reason: Maintenance and policy review", admin.paragraphs().get(1));
		assertTrue(String.join(" ", admin.paragraphs()).contains("does not override"));
		assertTrue(String.join(" ", admin.paragraphs()).contains("will not reconnect automatically"));
		assertFalse(admin.showAccessAction());
	}

	@Test void unknownIsTruthfulAndAllCasesPreserveOnlyKnownLocalData() {
		for (var reason : SharedFolderLocalNotice.Reason.values()) {
			String text = String.join(" ", notice(reason, true).paragraphs());
			assertTrue(text.contains("This device keeps the last synced copy"));
			assertFalse(text.contains("Everyone keeps"));
		}
		assertTrue(String.join(" ", notice(SharedFolderLocalNotice.Reason.UNKNOWN, true).paragraphs()).contains("not a confirmed membership or trial expiry"));
	}

	@Test void noticeSanitizesUntrustedReasonAndFolderText() {
		var value = new SharedFolderLocalNotice("Mine\nfolder", "\u0000", null, false, "Admin\r\nreason");
		assertEquals("Mine folder", value.folderName());
		assertEquals(SharedFolderLocalNotice.Reason.UNKNOWN, value.reason());
		assertFalse(value.administratorReason().contains("\n"));
	}
}
