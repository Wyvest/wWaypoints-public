package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointClipboardCutTest {
	@Test
	void waypointInsideLockedFolderIsRefusedBeforeTheClipboardIsBuilt() {
		WaypointManager manager = new WaypointManager();
		Waypoint folder = manager.createEmptyFolder("Folder", 0xFFFFFF);
		Waypoint item = manager.createWaypoint(BlockPos.ZERO, "Item", 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
		manager.addMemberToFolder(folder, item);
		folder.setLocked(true);
		assertFalse(item.isLocked());
		List<String> calls = new ArrayList<>();

		boolean handled = WaypointClipboardActions.cutSelectionToClipboard(null, List.of(item), List.of(item),
			selection -> selection.stream().anyMatch(manager::isLockedIncludingContainers),
			() -> { calls.add("payload"); return null; },
			() -> calls.add("clear"), deleted -> calls.add("delete"), calls::add);

		assertTrue(handled);
		assertEquals(List.of("Cannot cut locked items."), calls);
	}
}
