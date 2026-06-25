package com.wwaypoints.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HopliteSupplyDropServiceTest {
	@Test
	void nextNumberCountsExistingSupplyDropsOnly() {
		Waypoint firstSupply = waypoint("first");
		firstSupply.setAutoSupplyDrop(true);
		Waypoint normal = waypoint("normal");
		Waypoint secondSupply = waypoint("second");
		secondSupply.setAutoSupplyDrop(true);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(firstSupply, normal, secondSupply), Map.of(), Map.of(), Map.of());

		assertEquals(3, HopliteSupplyDropService.nextNumber(manager, null));
	}

	@Test
	void nextNumberUsesLargestExistingSupplyDropNumber() {
		Waypoint secondSupply = waypoint("second");
		secondSupply.setName("Supply Drop 2");
		secondSupply.setAutoSupplyDrop(true);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(secondSupply), Map.of(), Map.of(), Map.of());

		assertEquals(3, HopliteSupplyDropService.nextNumber(manager, null));
	}

	@Test
	void displayNameUsesConfiguredTemplate() {
		ModConfig config = new ModConfig();
		config.hopliteSupplyDropAppearance = new ModConfig.HopliteAppearance();
		config.hopliteSupplyDropAppearance.waypointName = "Drop #<#>";

		assertEquals("Drop #4", HopliteSupplyDropService.displayName(config, 4));
		assertEquals("Supply Drop 1", HopliteSupplyDropService.displayName(null, 0));
	}

	@Test
	void deleteOnArrivalDefaultsToEnabledUnlessConfigDisablesIt() {
		assertTrue(HopliteSupplyDropService.deleteOnArrivalDefault(null));
		ModConfig config = new ModConfig();
		config.hopliteSupplyDropDeleteOnArrivalDefault = Boolean.FALSE;

		assertFalse(HopliteSupplyDropService.deleteOnArrivalDefault(config));
	}

	private static Waypoint waypoint(String id) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "", false, Waypoint.Type.NORMAL);
	}
}
