package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointListLayoutCacheModelTest {
	@Test
	void completedFolderRevealIncludesChildrenPastTheFifteenthRow() {
		WaypointListLayoutCacheModel.Result result = compute(children("folder", null, 20));

		assertEquals(20, result.rowReveal().length);
		assertAll(
			"every folder child must remain renderable after the opening animation completes",
			revealAssertions(result.rowReveal())
		);
	}

	@Test
	void completedGroupRevealIncludesChildrenPastTheFifteenthRow() {
		WaypointListLayoutCacheModel.Result result = compute(children(null, "group", 20));

		assertEquals(20, result.rowReveal().length);
		assertAll(
			"every group child must remain renderable after the opening animation completes",
			revealAssertions(result.rowReveal())
		);
	}

	@Test
	void overflowChildrenReuseTheLastValidStaggerSlot() {
		WaypointListLayoutCacheModel.Result result = compute(children("folder", null, 20), 0.99f);

		float lastOriginalSlotReveal = result.rowReveal()[14];
		assertEquals(0.5f, lastOriginalSlotReveal, 0.0001f);
		for (int i = 15; i < result.rowReveal().length; i++) {
			assertEquals(lastOriginalSlotReveal, result.rowReveal()[i], 0.0001f, "row " + i);
		}
	}

	private static WaypointListLayoutCacheModel.Result compute(List<ListEntry> entries) {
		return compute(entries, 1.0f);
	}

	private static WaypointListLayoutCacheModel.Result compute(List<ListEntry> entries, float animationProgress) {
		return WaypointListLayoutCacheModel.compute(
			entries,
			null,
			null,
			null,
			null,
			10,
			100,
			0.0,
			20,
			2,
			entry -> animationProgress,
			id -> 1.0f,
			id -> 1.0f
		);
	}

	private static List<ListEntry> children(String folderId, String groupId, int count) {
		List<ListEntry> entries = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			Waypoint child = new Waypoint(
				"child-" + i,
				BlockPos.ZERO,
				"Child " + i,
				0xFFFFFF,
				"minecraft:stone",
				false,
				Waypoint.Type.NORMAL
			);
			entries.add(new ListEntry(child, groupId, folderId, 1, false, false));
		}
		return entries;
	}

	private static org.junit.jupiter.api.function.Executable[] revealAssertions(float[] reveals) {
		org.junit.jupiter.api.function.Executable[] assertions =
			new org.junit.jupiter.api.function.Executable[reveals.length];
		for (int i = 0; i < reveals.length; i++) {
			int index = i;
			assertions[i] = () -> assertEquals(1.0f, reveals[index], "row " + index);
		}
		return assertions;
	}
}
