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

	@Test void trialPolicyChangesRefreshWithoutAnAccountChange() {
		var observer = new SettingsSharingPage.SnapshotObserver();
		var free = new SharingAuthService.Snapshot(SharingAuthService.Status.SIGNED_IN, false, false, "", "", "", "");
		observer.shown(free, "");
		assertTrue(observer.changed(free, "Unlimited sharing until January 1"));
		observer.shown(free, "Unlimited sharing until January 1");
		for (int tick = 0; tick < 10_000; tick++) assertFalse(observer.changed(free, "Unlimited sharing until January 1"));
		assertTrue(observer.changed(free, ""));
	}

	@Test void aChangeSeenOutsideTheSharingPageRefreshesOnlyOnce() {
		var observer = new SettingsSharingPage.SnapshotObserver();
		var waiting = new SharingAuthService.Snapshot(SharingAuthService.Status.WAITING, false, false, "", "", "", "");
		var linked = new SharingAuthService.Snapshot(SharingAuthService.Status.SIGNED_IN, true, true, "", "", "", "");
		observer.shown(waiting, "");
		assertFalse(observer.acknowledge(waiting, ""));
		assertTrue(observer.acknowledge(linked, ""));
		for (int tick = 0; tick < 100; tick++) assertFalse(observer.acknowledge(linked, ""));
		assertTrue(observer.acknowledge(linked, "Trial"));
		assertFalse(observer.acknowledge(linked, "Trial"));
	}

	@Test void pushedAccountSnapshotRebuildsOnlyAfterARealChange() {
		var observer = new SettingsSharingPage.SnapshotObserver();
		var waiting = new SharingAuthService.Snapshot(SharingAuthService.Status.WAITING, false, false, "", "", "", "");
		var linked = new SharingAuthService.Snapshot(SharingAuthService.Status.SIGNED_IN, true, true, "", "", "", "");
		assertFalse(observer.changed(waiting));
		observer.shown(waiting);
		for (int tick = 0; tick < 10_000; tick++) assertFalse(observer.changed(waiting));
		assertTrue(observer.changed(linked));
		observer.shown(linked);
		assertFalse(observer.changed(linked));
	}
}
