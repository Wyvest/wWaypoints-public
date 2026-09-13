package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointDetailsActionLayoutTest {
	@Test
	void waypointActionUsesSendWhileLinkedFolderUsesInvite() {
		assertEquals("Send", WaypointDetailsActionLayout.sharingActionLabel(false));
		assertEquals("Invite", WaypointDetailsActionLayout.sharingActionLabel(true));
	}

	@Test
	void normalCoordinateEditingUsesBaseNameWidth() {
		WaypointDetailsActionLayout.NameFieldLayout layout = WaypointDetailsActionLayout.nameFieldLayout(
			100, 390, 108, 140, 999, true, false, true
		);

		assertEquals(108, layout.x());
		assertEquals(140, layout.width());
	}

	@Test
	void groupOrFolderEditingExpandsNameAcrossDetailsPane() {
		WaypointDetailsActionLayout.NameFieldLayout layout = WaypointDetailsActionLayout.nameFieldLayout(
			100, 390, 108, 140, 999, true, true, true
		);

		assertEquals(108, layout.x());
		assertEquals(374, layout.width());
	}

	@Test
	void hiddenCoordinatesExpandNameAcrossDetailsPane() {
		WaypointDetailsActionLayout.NameFieldLayout layout = WaypointDetailsActionLayout.nameFieldLayout(
			100, 390, 108, 140, 999, false, false, true
		);

		assertEquals(108, layout.x());
		assertEquals(374, layout.width());
	}
}
