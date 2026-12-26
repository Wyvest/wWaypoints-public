package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldBlockIconServiceTest {
	@Test
	void refreshRememberedDefaultBlockIconsStoresLatestNonAirBlock() {
		Waypoint waypoint = waypoint("minecraft:stone", defaultBlockComposition());
		waypoint.setPendingBlockIconResolution(true);
		WaypointManager manager = managerWith(waypoint);

		assertTrue(WorldBlockIconService.refreshRememberedDefaultBlockIcons(
			manager,
			new ModConfig(),
			wp -> "minecraft:dirt"
		));
		assertEquals("minecraft:dirt", waypoint.getIconId());
		assertFalse(waypoint.hasPendingBlockIconResolution());
	}

	@Test
	void refreshRememberedDefaultBlockIconsKeepsRememberedBlockWhenCurrentBlockIsAir() {
		Waypoint waypoint = waypoint("minecraft:stone", defaultBlockComposition());
		WaypointManager manager = managerWith(waypoint);

		assertFalse(WorldBlockIconService.refreshRememberedDefaultBlockIcons(
			manager,
			new ModConfig(),
			wp -> ""
		));
		assertEquals("minecraft:stone", waypoint.getIconId());
	}

	@Test
	void refreshRememberedDefaultBlockIconsDoesNotChangeExplicitBlockIconStyles() {
		Waypoint waypoint = waypoint("minecraft:stone", explicitBlockComposition("minecraft:diamond_block"));
		WaypointManager manager = managerWith(waypoint);

		assertFalse(WorldBlockIconService.refreshRememberedDefaultBlockIcons(
			manager,
			new ModConfig(),
			wp -> "minecraft:dirt"
		));
		assertEquals("minecraft:stone", waypoint.getIconId());
	}

	private static Waypoint waypoint(String rememberedIconId, LabelComposition composition) {
		Waypoint waypoint = new Waypoint("waypoint", BlockPos.ZERO, "Waypoint", 0xFFFFFF, rememberedIconId, false, Waypoint.Type.NORMAL);
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setLabelComposition(composition);
		return waypoint;
	}

	private static WaypointManager managerWith(Waypoint waypoint) {
		WaypointManager manager = new WaypointManager();
		manager.getInternal().add(waypoint);
		return manager;
	}

	private static LabelComposition defaultBlockComposition() {
		return explicitBlockComposition(WaypointIcons.DEFAULT_BLOCK_ICON_ID);
	}

	private static LabelComposition explicitBlockComposition(String iconId) {
		LabelComposition composition = new LabelComposition();
		composition.icon = new IconElement();
		composition.icon.source = IconElement.Source.BLOCK;
		composition.icon.iconId = iconId;
		return composition;
	}

	@Test
	void pendingImportsOnlyReadBlocksFromTheirOwnDimension() {
		Waypoint waypoint = waypoint("minecraft:grass_block", null);
		waypoint.setPendingBlockIconResolution(true);
		WaypointManager manager = managerWith(waypoint);

		assertFalse(WorldBlockIconService.resolvePendingBlockIconImports(
			manager, "minecraft:the_nether", "minecraft:overworld", pos -> "minecraft:dirt"));
		assertEquals("minecraft:grass_block", waypoint.getIconId());
		assertTrue(waypoint.hasPendingBlockIconResolution());

		assertTrue(WorldBlockIconService.resolvePendingBlockIconImports(
			manager, "minecraft:the_nether", "minecraft:the_nether", pos -> "minecraft:netherrack"));
		assertEquals("minecraft:netherrack", waypoint.getIconId());
		assertFalse(waypoint.hasPendingBlockIconResolution());
	}
}
