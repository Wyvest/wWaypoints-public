package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharedFolderVisualsTest {
	@Test
	void draftUsesSharedFolderEditorTitle() {
		Waypoint folder = new Waypoint("folder", BlockPos.ZERO, "Shared Folder", 0xFFC043, "minecraft:barrel", false, Waypoint.Type.FOLDER);
		SharedFolderDraftService.mark(folder);

		assertEquals("Edit Shared Folder", WaypointListModeHeaderRenderer.state(1, null, folder, false).title());
		assertEquals("Changes save automatically", WaypointListModeHeaderRenderer.state(1, null, folder, false).helperText());
		assertFalse(SharedFolderVisuals.usesSharedGradient(folder));
	}

	@Test
	void partyFolderUsesPartySpecificEditorHeader() {
		Waypoint folder = new Waypoint("party-folder", BlockPos.ZERO, "Party Folder", 0xFFC043, "minecraft:barrel", false, Waypoint.Type.FOLDER);
		var state = WaypointListModeHeaderRenderer.state(1, null, folder, true);

		assertEquals("Edit Party Folder", state.title());
		assertEquals("Party roster follows your Hoplite party", state.helperText());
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

	@Test
	void iconColumnsSpanTheWholeGradient() {
		int purple = 0xFFB15AE9;
		int last = SharedFolderVisuals.ICON_GRADIENT_COLUMNS - 1;

		assertEquals(SharedFolderVisuals.ultraGradientArgb(purple, 0.0F),
			SharedFolderVisuals.iconColumnArgb(purple, 0, SharedFolderVisuals.ICON_GRADIENT_COLUMNS));
		assertEquals(SharedFolderVisuals.ultraGradientArgb(purple, 1.0F),
			SharedFolderVisuals.iconColumnArgb(purple, last, SharedFolderVisuals.ICON_GRADIENT_COLUMNS));
	}
}
