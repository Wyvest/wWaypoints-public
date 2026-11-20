package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HideWaypointCycleTest {
	@Test
	void legacyZeroBecomesShowAllHideAll() {
		assertArrayEquals(new int[]{HideWaypointCycle.SHOW_ALL, HideWaypointCycle.HIDE_ALL}, HideWaypointCycle.fromLegacyThreshold(0));
	}

	@Test
	void legacyPositiveBecomesShowAllThenWithinThenHideAll() {
		assertArrayEquals(new int[]{HideWaypointCycle.SHOW_ALL, 100, HideWaypointCycle.HIDE_ALL}, HideWaypointCycle.fromLegacyThreshold(100));
	}

	@Test
	void addCreatesDefaultWithinWhenNoWithinBlocksExist() {
		assertArrayEquals(
			new int[]{HideWaypointCycle.SHOW_ALL, 100, HideWaypointCycle.HIDE_ALL},
			HideWaypointCycle.addNextThreshold(new int[]{HideWaypointCycle.SHOW_ALL, HideWaypointCycle.HIDE_ALL}, 0)
		);
	}

	@Test
	void addDoublesHighestWithinAndOrdersDescending() {
		assertArrayEquals(
			new int[]{HideWaypointCycle.SHOW_ALL, 2000, 1000, HideWaypointCycle.HIDE_ALL},
			HideWaypointCycle.addNextThreshold(new int[]{HideWaypointCycle.SHOW_ALL, 1000, HideWaypointCycle.HIDE_ALL}, 0)
		);
	}

	@Test
	void editingWithinToZeroTurnsItIntoHideAll() {
		assertArrayEquals(
			new int[]{HideWaypointCycle.SHOW_ALL, HideWaypointCycle.HIDE_ALL},
			HideWaypointCycle.replaceAt(new int[]{HideWaypointCycle.SHOW_ALL, 100}, 1, 0, 0)
		);
	}

	@Test
	void editingHideAllToPositiveTurnsItIntoWithin() {
		assertArrayEquals(
			new int[]{HideWaypointCycle.SHOW_ALL, 250},
			HideWaypointCycle.replaceAt(new int[]{HideWaypointCycle.SHOW_ALL, HideWaypointCycle.HIDE_ALL}, 1, 250, 0)
		);
	}

	@Test
	void showAllCannotBeDeleted() {
		int[] cycle = new int[]{HideWaypointCycle.SHOW_ALL, 100, HideWaypointCycle.HIDE_ALL};
		assertArrayEquals(cycle, HideWaypointCycle.deleteAt(cycle, 0, 0));
	}

	@Test
	void deletingLastNonShowAllBlockLeavesHideAll() {
		assertArrayEquals(
			new int[]{HideWaypointCycle.SHOW_ALL, HideWaypointCycle.HIDE_ALL},
			HideWaypointCycle.deleteAt(new int[]{HideWaypointCycle.SHOW_ALL, 100}, 1, 0)
		);
	}

	@Test
	void normalizeForcesAtLeastTwoCycleItems() {
		assertArrayEquals(
			new int[]{HideWaypointCycle.SHOW_ALL, HideWaypointCycle.HIDE_ALL},
			HideWaypointCycle.normalize(new int[]{HideWaypointCycle.SHOW_ALL}, 0)
		);
	}

	@Test
	void activeThresholdWrapsAroundCycle() {
		ModConfig cfg = new ModConfig();
		cfg.hideWaypointCycleThresholds = new int[]{HideWaypointCycle.SHOW_ALL, 200, HideWaypointCycle.HIDE_ALL};
		assertEquals(HideWaypointCycle.SHOW_ALL, HideWaypointCycle.activeThreshold(cfg, 0));
		assertEquals(200, HideWaypointCycle.activeThreshold(cfg, 1));
		assertEquals(HideWaypointCycle.HIDE_ALL, HideWaypointCycle.activeThreshold(cfg, 2));
		assertEquals(HideWaypointCycle.SHOW_ALL, HideWaypointCycle.activeThreshold(cfg, 3));
	}

	@Test
	void activeThresholdRefreshesAfterReplacingOrEditingTheCycle() {
		ModConfig cfg = new ModConfig();
		cfg.hideWaypointCycleThresholds = new int[]{HideWaypointCycle.SHOW_ALL, 200};
		assertEquals(200, HideWaypointCycle.activeThreshold(cfg, 1));

		cfg.hideWaypointCycleThresholds[1] = 400;
		assertEquals(400, HideWaypointCycle.activeThreshold(cfg, 1));

		cfg.hideWaypointCycleThresholds = new int[]{HideWaypointCycle.SHOW_ALL, 800};
		assertEquals(800, HideWaypointCycle.activeThreshold(cfg, 1));
	}

	@Test
	void activeThresholdRefreshesWhenTheLegacyThresholdChanges() {
		ModConfig cfg = new ModConfig();
		cfg.hideWaypointCycleThresholds = null;
		cfg.hideWaypointsDistanceThreshold = 100;
		assertEquals(100, HideWaypointCycle.activeThreshold(cfg, 1));

		cfg.hideWaypointsDistanceThreshold = 200;
		assertEquals(200, HideWaypointCycle.activeThreshold(cfg, 1));
	}
}
