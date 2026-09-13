package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointSharePresentationTest {
	@Test
	void localFolderUsesSendFolderPresentation() {
		Waypoint folder = waypoint("folder", "Mining", Waypoint.Type.FOLDER);

		assertTrue(WaypointSharePresentation.singleFolder(List.of(folder)));
		assertEquals("Send Folder", WaypointSharePresentation.title(List.of(folder), false, false));
		assertEquals("Folder sent.", WaypointSharePresentation.sentNotice(true, 1));
	}

	@Test
	void ordinaryWaypointAndMultiSelectionUseSendTerminology() {
		Waypoint point = waypoint("point", "Home", Waypoint.Type.NORMAL);

		assertFalse(WaypointSharePresentation.singleFolder(List.of(point)));
		assertEquals("Send Waypoint", WaypointSharePresentation.title(List.of(point), false, false));
		assertEquals("Send Waypoints", WaypointSharePresentation.title(List.of(point, point), false, false));
		assertEquals("Send", WaypointSharePresentation.sendButtonLabel(false, 1));
		assertEquals("Send to 3", WaypointSharePresentation.sendButtonLabel(false, 3));
	}

	@Test
	void linkedFolderKeepsManageTerminology() {
		Waypoint folder = waypoint("folder", "  Mining Team  ", Waypoint.Type.FOLDER);

		assertEquals("Manage Mining Team", WaypointSharePresentation.title(List.of(folder), false, true));
		assertEquals("Share Folder", WaypointSharePresentation.title(List.of(folder), true, false));
	}

	private static Waypoint waypoint(String id, String name, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, name, 0x55AAFF, "minecraft:barrel", false, type);
	}
}
