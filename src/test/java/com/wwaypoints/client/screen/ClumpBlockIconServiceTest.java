package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClumpBlockIconServiceTest {
	private static final String DEFAULT_ICON = "minecraft:grass_block";

	@Test
	void majorityIconIgnoresMissingMembersAndBlankResolvedIcons() {
		Map<BlockPos, String> icons = Map.of(
			new BlockPos(1, 2, 3), "minecraft:stone",
			new BlockPos(4, 5, 6), "minecraft:stone",
			new BlockPos(7, 8, 9), ""
		);
		assertEquals(
			"minecraft:stone",
			ClumpBlockIconService.majorityIconId(
				List.of(member(1, 2, 3), member(4, 5, 6), member(7, 8, 9)),
				icons::get
			)
		);
	}

	@Test
	void mostCommonIconPreservesEncounterOrderForTieSelection() {
		Map<BlockPos, String> icons = Map.of(
			new BlockPos(1, 0, 0), "minecraft:stone",
			new BlockPos(2, 0, 0), "minecraft:dirt"
		);
		ClumpIconChoice choice = ClumpBlockIconService.mostCommonIcon(
			List.of(member(1, 0, 0), member(2, 0, 0)),
			"minecraft:dirt",
			icons::get,
			DEFAULT_ICON,
			bound -> bound - 1
		);
		assertEquals("minecraft:dirt", choice.iconId);
		assertTrue(choice.containsCurrent);
	}

	@Test
	void mostCommonIconFallsBackWhenNoWorldBlocksResolve() {
		ClumpIconChoice choice = ClumpBlockIconService.mostCommonIcon(
			List.of(member(1, 0, 0)),
			DEFAULT_ICON,
			pos -> null,
			DEFAULT_ICON,
			bound -> 0
		);
		assertEquals(DEFAULT_ICON, choice.iconId);
		assertTrue(choice.containsCurrent);

		ClumpIconChoice differentCurrent = ClumpBlockIconService.mostCommonIcon(
			List.of(),
			"minecraft:stone",
			pos -> null,
			DEFAULT_ICON,
			bound -> 0
		);
		assertFalse(differentCurrent.containsCurrent);
	}

	private static ClumpData.Member member(int x, int y, int z) {
		return new ClumpData.Member(new BlockPos(x, y, z), "", 0xFFFFFF, "");
	}
}
