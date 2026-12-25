package com.wwaypoints.client;

import com.wwaypoints.client.WaypointWorldRenderer.BlockRenderEntry;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointOutlineBatchOrderTest {
	@Test
	void groupsByDrawTypeAndKeepsListOrderWithinAGroup() {
		List<BlockRenderEntry> entries = new ArrayList<>(List.of(
			entry(true, 2.0F, 1), entry(false, 2.0F, 2), entry(true, 4.0F, 3),
			entry(false, 4.0F, 4), entry(true, 2.0F, 5), entry(false, 2.0F, 6)
		));

		entries.sort(BlockRenderEntry.OUTLINE_BATCH_ORDER);

		assertEquals(List.of(4, 2, 6, 3, 1, 5), entries.stream().map(BlockRenderEntry::outlineAlpha).toList());
	}

	private static BlockRenderEntry entry(boolean throughWalls, float thickness, int id) {
		return new BlockRenderEntry(null, throughWalls, false, id, 0, thickness);
	}
}
