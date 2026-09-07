package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointDataRevision;
import com.wwaypoints.client.WaypointManager;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointUndoExternalRevisionTest {
	@Test
	void snapshotBecomesStaleAfterExternalWaypointChange() {
		UndoState snapshot = WaypointUndoSnapshotService.capture(
			new WaypointManager(), null, Set.of(), 0.0, 0.0, ""
		);
		assertTrue(WaypointListUndoController.hasCurrentExternalRevision(snapshot));

		WaypointDataRevision.markExternalChange();

		assertFalse(WaypointListUndoController.hasCurrentExternalRevision(snapshot));
	}
}
