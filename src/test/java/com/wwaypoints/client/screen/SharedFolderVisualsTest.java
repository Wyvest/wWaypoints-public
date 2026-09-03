package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class SharedFolderVisualsTest {
	@Test
	void draftUsesSharedFolderEditorTitle() {
		Waypoint folder = new Waypoint("folder", BlockPos.ZERO, "Shared Folder", 0xFFC043, "minecraft:barrel", false, Waypoint.Type.FOLDER);
		SharedFolderDraftService.mark(folder);

		assertEquals("Edit Shared Folder", WaypointListModeHeaderRenderer.state(1, null, folder).title());
	}

	@Test
	void analogousGradientPreservesAlphaAndVariesAnyColor() {
		int yellow = 0x7FFFC043;
		int start = SharedFolderVisuals.analogousGradientArgb(yellow, 0.0F);
		int end = SharedFolderVisuals.analogousGradientArgb(yellow, 1.0F);

		assertEquals(0x7F, start >>> 24);
		assertEquals(0x7F, end >>> 24);
		assertNotEquals(start, end);
		assertNotEquals(
			SharedFolderVisuals.analogousGradientArgb(0xFFFFFFFF, 0.0F),
			SharedFolderVisuals.analogousGradientArgb(0xFFFFFFFF, 1.0F)
		);
	}
}
