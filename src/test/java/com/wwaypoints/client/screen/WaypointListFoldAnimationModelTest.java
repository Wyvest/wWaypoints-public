package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WaypointListFoldAnimationModelTest {
	private final Map<String, Boolean> targets = new HashMap<>();
	private final Map<String, Float> progress = new HashMap<>();
	private final Set<String> folded = new HashSet<>();
	private final Set<String> closing = new HashSet<>();

	@Test
	void saveSeesEveryClosedContainerBeforeTheFirstFrame() {
		folded.add("already");
		assertEquals(Set.of("a", "b"), setOpen(Set.of("already", "a", "b"), false));
		assertEquals(Set.of("already", "a", "b"), folded);
		assertEquals(Set.of("a", "b"), closing);
		assertEquals(1f, height("a"));
		assertFalse(advance(0.5f));
		assertTrue(advance(0.5f));
		assertTrue(closing.isEmpty());
		assertTrue(targets.isEmpty());
		assertTrue(progress.isEmpty());
		assertEquals(0f, height("b"));
	}

	@Test
	void reversingMidAnimationChangesTheSavedChoiceAndKeepsTheVisibleHeight() {
		var ids = Set.of("a");
		setOpen(ids, false);
		advance(0.2f);
		float partial = height("a");
		assertTrue(partial > 0f && partial < 1f);
		setOpen(ids, true);
		assertTrue(folded.isEmpty());
		assertTrue(closing.isEmpty());
		assertEquals(partial, height("a"), 0.0001f);
		advance(0.1f);
		float reopened = height("a");
		assertTrue(reopened > partial);
		setOpen(ids, false);
		assertEquals(reopened, height("a"), 0.0001f);
		assertTrue(advance(1.0f));
		assertEquals(ids, folded);
	}

	@Test
	void disablingAnimationsCanFinishMixedTargetsInOnePass() {
		folded.add("a");
		setOpen(Set.of("a"), true);
		setOpen(Set.of("b"), false);
		assertTrue(advance(1.0f));
		assertEquals(Set.of("b"), folded);
		assertEquals(1f, height("a"));
		assertEquals(0f, height("b"));
		assertTrue(targets.isEmpty());
		assertFalse(advance(1.0f));
	}

	@Test
	void draggingDuringCollapseRemovesTemporaryRowsWithoutReopeningOnDrop() {
		setOpen(Set.of("moving", "other"), false);
		advance(0.35f);
		assertTrue(height("moving") > 0f);
		assertTrue(WaypointListFoldAnimationModel.collapseForDrag("moving", folded, closing, targets, progress));
		assertEquals(0f, height("moving"));
		assertTrue(folded.contains("moving"));
		assertEquals(Set.of("other"), closing);
		assertEquals(Set.of("other"), targets.keySet());
		assertEquals(Set.of("other"), progress.keySet());
		assertFalse(WaypointListFoldAnimationModel.collapseForDrag("moving", folded, closing, targets, progress));
		assertTrue(advance(1f));
		assertTrue(WaypointListFoldAnimationModel.collapseForDrag("open", folded, closing, targets, progress));
		assertEquals(0f, height("open"));
	}

	private Set<String> setOpen(Set<String> ids, boolean open) {
		return WaypointListFoldAnimationModel.setOpen(ids, open, folded, closing,
			(id, target) -> WaypointListFoldAnimationModel.setTarget(id, target, targets, progress));
	}

	private float height(String id) {
		return WaypointListFoldAnimationModel.easedProgress(id, progress, targets, folded);
	}

	private boolean advance(float step) {
		return WaypointListFoldAnimationModel.advance(targets, progress, closing, step);
	}
}
