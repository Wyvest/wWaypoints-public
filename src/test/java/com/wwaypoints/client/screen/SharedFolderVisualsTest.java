package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharedFolderVisualsTest {
	@Test
	void draftUsesSharedFolderEditorTitle() {
		Waypoint folder = new Waypoint("folder", BlockPos.ZERO, "Shared Folder", 0xFFC043, "minecraft:barrel", false, Waypoint.Type.FOLDER);
		SharedFolderDraftService.mark(folder);

		assertEquals("Edit Shared Folder", WaypointListModeHeaderRenderer.state(1, null, folder).title());
	}

	@Test
	void ultraGradientPreservesAlphaAndUsesProminentBlueOffset() {
		int purple = 0x7FB15AE9;
		int start = SharedFolderVisuals.ultraGradientArgb(purple, 0.0F);
		int end = SharedFolderVisuals.ultraGradientArgb(purple, 1.0F);

		assertEquals(0x7F, start >>> 24);
		assertEquals(0x7F, end >>> 24);
		assertNotEquals(start, end);
		int startBlue = start & 0xFF;
		int startRed = (start >> 16) & 0xFF;
		assertTrue(startBlue > startRed);
	}
}
