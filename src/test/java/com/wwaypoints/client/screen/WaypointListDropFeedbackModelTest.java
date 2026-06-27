package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointListDropFeedbackModelTest {
	@Test
	void rejectedContainerDropShakesContainerIndicator() {
		ListEntry dragged = entry(waypoint("dragged", Waypoint.Type.NORMAL));
		ListEntry hoveredContainer = folderHeader(waypoint("hoplite", Waypoint.Type.FOLDER));
		ListEntry rowUnderMouse = entry(waypoint("child", Waypoint.Type.NORMAL));
		ResolvedDropTarget resolved = new ResolvedDropTarget(
			DropMode.INVALID,
			new DropTarget(rowUnderMouse, false),
			0,
			hoveredContainer,
			"Not allowed.",
			false
		);
		DragIntentState dragState = new DragIntentState(DragIntent.INVALID, new DropTarget(rowUnderMouse, false), false, "Not allowed.", 0);

		assertEquals(
			List.of("hoplite"),
			WaypointListDropFeedbackModel.rejectedIds(resolved, dragState, false, List.of(), dragged)
		);
	}

	private static ListEntry entry(Waypoint waypoint) {
		return new ListEntry(waypoint, null, null, 0, false, false);
	}

	private static ListEntry folderHeader(Waypoint waypoint) {
		return new ListEntry(waypoint, null, null, 0, false, true);
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
