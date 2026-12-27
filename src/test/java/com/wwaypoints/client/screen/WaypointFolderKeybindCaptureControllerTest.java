package com.wwaypoints.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WaypointFolderKeybindCaptureControllerTest {
	@Test
	void waitingForAKeyEndsWhenAnotherRowIsSelectedOrTheFolderCannotBeEdited() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);

		assertTrue(WaypointFolderKeybindCaptureController.stillEditing("folder", folder, 0, false));
		assertFalse(WaypointFolderKeybindCaptureController.stillEditing("folder", waypoint("other", Waypoint.Type.FOLDER), 0, false));
		assertFalse(WaypointFolderKeybindCaptureController.stillEditing("folder", waypoint("normal", Waypoint.Type.NORMAL), 0, false));
		assertFalse(WaypointFolderKeybindCaptureController.stillEditing("folder", null, 0, false));
		assertFalse(WaypointFolderKeybindCaptureController.stillEditing("folder", folder, 2, false));
		assertFalse(WaypointFolderKeybindCaptureController.stillEditing("folder", folder, 0, true));
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
