package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.WaypointStorage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaypointPendingEditTest {
	private final WaypointStorage.WorldLocation home = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, "Home");
	private final WaypointUndoHistoryStore.Context context = new WaypointUndoHistoryStore.Context("world", home, "minecraft:overworld", 1);
	private final WaypointListTickController.PendingEdit edit = new WaypointListTickController.PendingEdit(context, 7, 10_000L);

	@Test
	void closeCanSaveImmediatelyAndTickWaitsForIdleTime() {
		assertFalse(edit.due(10_249L));
		assertTrue(edit.needsSave(context, 7));
		assertTrue(edit.due(10_250L));
		// A navigation, create or delete already queued the entire manager.
		assertFalse(edit.needsSave(context, 8));
	}

	@Test
	void aFurtherEditAfterAnExplicitSaveHasItsOwnDeadline() {
		var next = new WaypointListTickController.PendingEdit(context, 8, 10_190L);
		assertFalse(next.due(10_250L));
		assertTrue(next.due(10_440L));
		assertTrue(next.needsSave(context, 8));
	}

	@Test
	void lateScreenRemovalDoesNotScheduleASaveAgainstAReplacement() {
		var server = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, "Home");
		assertFalse(edit.needsSave(new WaypointUndoHistoryStore.Context("world", home, "minecraft:the_nether", 1), 7));
		assertFalse(edit.needsSave(new WaypointUndoHistoryStore.Context("world", home, "minecraft:overworld", 2), 7));
		assertFalse(edit.needsSave(new WaypointUndoHistoryStore.Context("world", server, "minecraft:overworld", 1), 7));
		assertFalse(edit.needsSave(new WaypointUndoHistoryStore.Context("other", home, "minecraft:overworld", 1), 7));
	}
}
