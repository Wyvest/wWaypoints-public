package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class HideWaypointCycleConfigTest {
	@Test
	void importWithoutCycleUsesLegacyZeroThreshold() {
		ModConfig cfg = ConfigStorage.fromJson("""
			{
			  "hideWaypointsDistanceThreshold": 0
			}
			""");

		assertArrayEquals(new int[]{HideWaypointCycle.SHOW_ALL, HideWaypointCycle.HIDE_ALL}, cfg.hideWaypointCycleThresholds);
	}

	@Test
	void importWithoutCycleUsesLegacyPositiveThreshold() {
		ModConfig cfg = ConfigStorage.fromJson("""
			{
			  "hideWaypointsDistanceThreshold": 100
			}
			""");

		assertArrayEquals(new int[]{HideWaypointCycle.SHOW_ALL, 100, HideWaypointCycle.HIDE_ALL}, cfg.hideWaypointCycleThresholds);
	}

	@Test
	void importWithCyclePreservesCycleField() {
		ModConfig cfg = ConfigStorage.fromJson("""
			{
			  "hideWaypointsDistanceThreshold": 100,
			  "hideWaypointCycleThresholds": [-1, 200, 100, 0]
			}
			""");

		assertArrayEquals(new int[]{HideWaypointCycle.SHOW_ALL, 200, 100, HideWaypointCycle.HIDE_ALL}, cfg.hideWaypointCycleThresholds);
	}

	@Test
	void importWithSingleItemCycleGetsHideAllFallback() {
		ModConfig cfg = ConfigStorage.fromJson("""
			{
			  "hideWaypointsDistanceThreshold": 0,
			  "hideWaypointCycleThresholds": [-1]
			}
			""");

		assertArrayEquals(new int[]{HideWaypointCycle.SHOW_ALL, HideWaypointCycle.HIDE_ALL}, cfg.hideWaypointCycleThresholds);
	}
}
