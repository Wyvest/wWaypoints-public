package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClumpBlockIconServiceTest {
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

	private static ClumpData.Member member(int x, int y, int z) {
		return new ClumpData.Member(new BlockPos(x, y, z), "", 0xFFFFFF, "");
	}
}
