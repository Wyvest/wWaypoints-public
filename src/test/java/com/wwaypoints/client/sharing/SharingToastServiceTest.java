package com.wwaypoints.client.sharing;

import com.wwaypoints.client.screen.UiToast;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharingToastServiceTest {
	@BeforeEach void startClean() { UiToast.clear(); }
	@AfterEach void clear() { UiToast.clear(); }

	@Test void allInvitationTypesUseStyledCardsWithTheSenderAndExistingInviteAsset() {
		for (var type : WaypointSharingService.InvitationType.values()) {
			SharingToastService.invitationsReceived(List.of(invitation(type, "wSmoothie")));
			UiToast toast = UiToast.current(System.currentTimeMillis());
			assertEquals("New sharing invitation", toast.title());
			assertEquals(UiToast.Icon.INVITATION, toast.icon());
			assertTrue(toast.text().contains("wSmoothie"));
		}
		SharingToastService.invitationsReceived(List.of(invitation(WaypointSharingService.InvitationType.PARTY, "")));
		assertTrue(UiToast.current(System.currentTimeMillis()).text().startsWith("Someone"));
	}

	@Test void invitationBatchesStayReadableAndDoNotReplaceRestrictionNotices() {
		UiToast.post("restrictions", "W Utilities", "Restricted", UiToast.Level.WARN, UiToast.Icon.RESTRICTION, System.currentTimeMillis());
		var invitation = invitation(WaypointSharingService.InvitationType.SHARED_FOLDER, "wSmoothie");
		SharingToastService.invitationsReceived(List.of(invitation, invitation));
		assertEquals("2 requests are waiting in Waypoints.", UiToast.current(System.currentTimeMillis()).text());
		assertEquals(2, UiToast.visible(System.currentTimeMillis()).size());
		SharingToastService.invitationsReceived(List.of());
		assertEquals(2, UiToast.visible(System.currentTimeMillis()).size());
	}

	@Test void deliveryFolderAndPartyNoticesUseMatchingIconsAndSeverities() {
		SharingToastService.waypointReceived("wSmoothie");
		assertEquals(UiToast.Icon.WAYPOINT, UiToast.current(System.currentTimeMillis()).icon());
		SharingToastService.folderInvited("wSmoothie");
		assertEquals(UiToast.Icon.INVITATION, UiToast.current(System.currentTimeMillis()).icon());
		SharingToastService.folderLimitReached();
		assertEquals(UiToast.Icon.FOLDER, UiToast.current(System.currentTimeMillis()).icon());
		assertEquals(UiToast.Level.WARN, UiToast.current(System.currentTimeMillis()).level());
		SharingToastService.folderSyncPaused();
		assertEquals("Shared folder sync paused", UiToast.current(System.currentTimeMillis()).title());
		SharingToastService.partyDisbanded("wSmoothie");
		assertEquals(UiToast.Icon.PARTY, UiToast.current(System.currentTimeMillis()).icon());
	}

	private static WaypointSharingService.Invitation invitation(WaypointSharingService.InvitationType type, String sender) {
		return new WaypointSharingService.Invitation("id", type, WaypointSharingService.InvitationDirection.INCOMING,
			sender, "recipient", "uuid", "name", "dimension", 0L, null);
	}
}
