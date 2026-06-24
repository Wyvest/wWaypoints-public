package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HopliteAutoPickServiceTest {
	@Test
	void recognizesFlaggedAndLegacyAutoPickWaypoints() {
		Waypoint flagged = waypoint("flagged", 0x123456, "minecraft:stone", "anything");
		flagged.setAutoPickWaypoint(true);
		Waypoint legacy = waypoint("legacy", HopliteAutoPickService.WAYPOINT_COLOR, HopliteAutoPickService.waypointIconId(), "AutoPick x12");
		Waypoint wrongName = waypoint("wrongName", HopliteAutoPickService.WAYPOINT_COLOR, HopliteAutoPickService.waypointIconId(), "Pick x12");
		Waypoint wrongColor = waypoint("wrongColor", 0xFFFFFF, HopliteAutoPickService.waypointIconId(), "AutoPick x12");

		assertTrue(HopliteAutoPickService.isWaypoint(flagged));
		assertTrue(HopliteAutoPickService.isWaypoint(legacy));
		assertFalse(HopliteAutoPickService.isWaypoint(wrongName));
		assertFalse(HopliteAutoPickService.isWaypoint(wrongColor));
	}

	@Test
	void deleteOnArrivalDefaultsToEnabledUnlessConfigDisablesIt() {
		assertTrue(HopliteAutoPickService.deleteOnArrivalDefault(null));
		ModConfig config = new ModConfig();
		config.hopliteAutoPickDeleteOnArrivalDefault = Boolean.FALSE;

		assertFalse(HopliteAutoPickService.deleteOnArrivalDefault(config));
	}

	private static Waypoint waypoint(String id, int color, String iconId, String name) {
		return new Waypoint(id, BlockPos.ZERO, name, color, iconId, false, Waypoint.Type.NORMAL);
	}
}
