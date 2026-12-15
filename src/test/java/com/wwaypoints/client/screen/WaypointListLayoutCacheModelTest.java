package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

	@Test
	void steadyAndScrolledRowsReuseBuffersAndRespectFractionalEdges() {
		var model = new WaypointListLayoutCacheModel(null, null, null);
		var entries = children(null, null, 80);
		var initial = model.layout(entries, 9, 179, 0, 23, 3, false);
		assertSame(initial, model.layout(entries, 9, 179, 0, 23, 3, false));
		for (double scroll : new double[]{0, 0.5, 19.5, 22.99, 475.5, 1319.50001, 1672.0}) {
			var rows = model.layout(entries, 9, 179, scroll, 23, 3, false);
			assertSame(initial.rowTops(), rows.rowTops());
			for (int i = 0; i < entries.size(); ++i) {
				double y = rows.rowTops()[i];
				if (y + 20 >= 9 && y <= 188) {
					assertTrue(i >= model.firstVisible(20) && i < model.endVisible());
				}
			}
			for (double y = 7.5; y <= 190; y += 0.25) {
				var expected = WaypointListHitGeometry.entryAt(y, entries, rows.rowTops(), rows.rowClipTops(),
					rows.rowClipBottoms(), rows.rowReveal(), 9, 179, 20);
				assertSame(expected, WaypointListHitGeometry.uniformEntryAt(y, entries, rows.rowTops(), 9, 179, 23, 20));
			}
		}
		var resized = model.layout(entries, 12, 205, 90.5, 24, 2, false);
		assertEquals(12, resized.rowClipTops()[0]);
		assertEquals(217, resized.rowClipBottoms()[0]);
		assertEquals(12 - 90.5 + 79 * 24, resized.rowTops()[79]);
		assertEquals(80 * 24 - 2, resized.contentHeight());
		assertEquals(0, model.layout(List.of(), 12, 205, 0, 24, 2, false).contentHeight());
	}

	@Test
	void sameLengthReplacementAndEveryAnimationFrameRefreshClipsAndHitOrder() {
		float[] progress = {0.5f};
		var model = new WaypointListLayoutCacheModel(e -> progress[0], id -> progress[0], id -> 1f);
		var entries = children("folder", null, 3);
		var folder = new Waypoint("folder", BlockPos.ZERO, "", 0, "", false, Waypoint.Type.FOLDER);
		entries.set(0, new ListEntry(folder, null, "folder", 0, false, true));
		var folded = model.layout(entries, 10, 100, 0, 20, 2, true);
		assertEquals(38, folded.contentHeight());
		assertEquals(50, folded.rowClipBottoms()[1]);
		assertSame(folded, model.layout(entries, 10, 100, 0, 20, 2, true));
		progress[0] = 0.75f;
		model.invalidate();
		var opening = model.layout(entries, 10, 100, 0, 20, 2, true);
		assertEquals(48, opening.contentHeight());
		assertEquals(60, opening.rowClipBottoms()[2]);
		model.invalidate();
		var replacement = model.layout(children(null, null, 3), 10, 100, 0, 20, 2, true);
		assertEquals(58, replacement.contentHeight());
		assertEquals(110, replacement.rowClipBottoms()[1]);
		var settled = model.layout(entries, 10, 100, 0, 20, 2, false);
		assertEquals(1.0f, settled.rowReveal()[2]);
		assertEquals(10, settled.rowClipTops()[2]);
		assertEquals(58, settled.contentHeight());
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
