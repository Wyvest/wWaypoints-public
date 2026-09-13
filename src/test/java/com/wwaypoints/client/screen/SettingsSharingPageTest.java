package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.SharingAuthService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsSharingPageTest {
	@Test void connectingAndUnlinkingStayInMembershipRow() {
		for (boolean connected : new boolean[]{false, true}) {
			for (SharingAuthService.Status status : SharingAuthService.Status.values()) {
				var state = new SharingAuthService.Snapshot(status, connected, connected, "", "", "", "");
				assertEquals(status == SharingAuthService.Status.STARTING || status == SharingAuthService.Status.WAITING,
					SettingsSharingPage.membershipPending(state));
			}
		}
		assertFalse(SettingsSharingPage.membershipPending(null));
	}
}
