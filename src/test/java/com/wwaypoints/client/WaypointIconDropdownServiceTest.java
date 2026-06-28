package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.IconElement;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WaypointIconDropdownServiceTest {
	private static final String DEFAULT = "__default__";
	private static final String MULTIPLE = "__multiple__";
	private static final String FALLBACK = "minecraft:grass_block";

	@Test
	void pinnedBlockIconValuesPreserveDefaultSelectedMultipleAndPinnedOrder() {
		assertEquals(
			List.of(DEFAULT, "minecraft:stone", "minecraft:dirt"),
			WaypointIconDropdownService.pinnedBlockIconValues(DEFAULT, MULTIPLE, "minecraft:stone", List.of(" minecraft:dirt ", "minecraft:stone", ""))
		);
		assertEquals(
			List.of(DEFAULT, MULTIPLE, "minecraft:stone"),
			WaypointIconDropdownService.pinnedBlockIconValues(DEFAULT, MULTIPLE, MULTIPLE, List.of("minecraft:stone"))
		);
	}

	@Test
	void blockDropdownValueUsesMixedThenDefaultSentinelThenExplicitIcon() {
		IconElement explicit = blockIcon("minecraft:stone");
		assertEquals(MULTIPLE, WaypointIconDropdownService.blockDropdownValue(MULTIPLE, explicit, DEFAULT, id -> false));
		assertEquals(DEFAULT, WaypointIconDropdownService.blockDropdownValue(null, null, DEFAULT, id -> false));
		assertEquals(DEFAULT, WaypointIconDropdownService.blockDropdownValue(null, blockIcon(FALLBACK), DEFAULT, FALLBACK::equals));
		assertEquals("minecraft:stone", WaypointIconDropdownService.blockDropdownValue(null, explicit, DEFAULT, id -> false));
	}

	@Test
	void sourceChangeToBlockUsesDefaultBlockForNonBlockSources() {
		assertEquals(DEFAULT, WaypointIconDropdownService.iconIdAfterSourceChange(
			IconElement.Source.FIRST_LETTER,
			IconElement.Source.BLOCK,
			FALLBACK,
			DEFAULT,
			DEFAULT::equals
		));
		assertEquals(DEFAULT, WaypointIconDropdownService.iconIdAfterSourceChange(
			IconElement.Source.CUSTOM,
			IconElement.Source.BLOCK,
			"minecraft:stone",
			DEFAULT,
			DEFAULT::equals
		));
	}

	@Test
	void sourceChangePreservesExplicitExistingBlockIcon() {
		assertEquals("minecraft:grass_block", WaypointIconDropdownService.iconIdAfterSourceChange(
			IconElement.Source.BLOCK,
			IconElement.Source.BLOCK,
			"minecraft:grass_block",
			DEFAULT,
			DEFAULT::equals
		));
		assertEquals("minecraft:stone", WaypointIconDropdownService.iconIdAfterSourceChange(
			IconElement.Source.BLOCK,
			IconElement.Source.FIRST_LETTER,
			"minecraft:stone",
			DEFAULT,
			DEFAULT::equals
		));
	}

	@Test
	void resolveAndRotateBlockDropdownValuesMatchExistingBehavior() {
		assertEquals("mixed", WaypointIconDropdownService.resolveBlockDropdownIconId(MULTIPLE, MULTIPLE, DEFAULT, "mixed", "default", FALLBACK));
		assertEquals("default", WaypointIconDropdownService.resolveBlockDropdownIconId(DEFAULT, MULTIPLE, DEFAULT, "mixed", "default", FALLBACK));
		assertEquals(FALLBACK, WaypointIconDropdownService.resolveBlockDropdownIconId("", MULTIPLE, DEFAULT, "mixed", "default", FALLBACK));

		assertNull(WaypointIconDropdownService.mixedBulkDropdownValue(List.of("one"), MULTIPLE));
		assertEquals(MULTIPLE, WaypointIconDropdownService.mixedBulkDropdownValue(List.of("one", "two"), MULTIPLE));
		assertEquals(FALLBACK, WaypointIconDropdownService.rotatingValue(List.of(), FALLBACK, 0L));
		assertEquals("one", WaypointIconDropdownService.rotatingValue(List.of("one", "two"), FALLBACK, 0L));
		assertEquals("two", WaypointIconDropdownService.rotatingValue(List.of("one", "two"), FALLBACK, 1000L));
	}

	@Test
	void explicitBulkBlockIconIdsRequireEveryNonFolderTargetToHaveExplicitBlockIcon() {
		Waypoint first = waypoint(Waypoint.Type.NORMAL);
		Waypoint second = waypoint(Waypoint.Type.NORMAL);
		Waypoint folder = waypoint(Waypoint.Type.FOLDER);
		assertEquals(
			List.of("minecraft:stone", "minecraft:dirt"),
			WaypointIconDropdownService.explicitBulkBlockIconIds(
				List.of(first, folder, second),
				wp -> wp == first ? blockIcon("minecraft:stone") : blockIcon("minecraft:dirt"),
				FALLBACK::equals
			)
		);
		assertTrue(WaypointIconDropdownService.explicitBulkBlockIconIds(
			List.of(first, second),
			wp -> wp == first ? blockIcon("minecraft:stone") : blockIcon(FALLBACK),
			FALLBACK::equals
		).isEmpty());
		assertTrue(WaypointIconDropdownService.explicitBulkBlockIconIds(List.of(folder), wp -> blockIcon("minecraft:stone"), FALLBACK::equals).isEmpty());
	}

	@Test
	void defaultBlockPreviewIconIdsPreferWorldBlocksThenRememberedBlocksThenFallback() {
		Waypoint first = waypoint(Waypoint.Type.NORMAL);
		Waypoint second = waypoint(Waypoint.Type.NORMAL);
		Waypoint folder = waypoint(Waypoint.Type.FOLDER);
		assertEquals(
			List.of("minecraft:stone", "minecraft:dirt"),
			WaypointIconDropdownService.defaultBlockPreviewIconIds(
				List.of(first, folder, second),
				true,
				null,
				wp -> wp == first ? "minecraft:stone" : wp == second ? "minecraft:dirt" : "minecraft:ignored",
				wp -> "minecraft:remembered",
				FALLBACK
			)
		);
		assertEquals(
			List.of("minecraft:remembered"),
			WaypointIconDropdownService.defaultBlockPreviewIconIds(
				List.of(first, second),
				true,
				null,
				wp -> "",
				wp -> wp == first ? "minecraft:remembered" : "",
				FALLBACK
			)
		);
		assertEquals(
			List.of(FALLBACK),
			WaypointIconDropdownService.defaultBlockPreviewIconIds(List.of(first), true, null, wp -> null, wp -> "", FALLBACK)
		);
	}

	@Test
	void defaultBlockPreviewIconIdsUseSingleTargetOutsideBulkEditing() {
		Waypoint single = waypoint(Waypoint.Type.NORMAL);
		Waypoint ignoredBulk = waypoint(Waypoint.Type.NORMAL);
		assertEquals(
			List.of("minecraft:single"),
			WaypointIconDropdownService.defaultBlockPreviewIconIds(
				List.of(ignoredBulk),
				false,
				single,
				wp -> wp == single ? "minecraft:single" : "minecraft:bulk",
				wp -> "minecraft:remembered",
				FALLBACK
			)
		);
	}

	@Test
	void currentBlockIconIdPreservesDropdownAndFallbackPrecedence() {
		assertEquals("mixed", WaypointIconDropdownService.currentBlockIconId(
			MULTIPLE, MULTIPLE, DEFAULT, "mixed", "default", "world", blockIcon("minecraft:stone"), "remembered", FALLBACK, FALLBACK::equals
		));
		assertEquals("default", WaypointIconDropdownService.currentBlockIconId(
			DEFAULT, MULTIPLE, DEFAULT, "mixed", "default", "world", blockIcon("minecraft:stone"), "remembered", FALLBACK, FALLBACK::equals
		));
		assertEquals("world", WaypointIconDropdownService.currentBlockIconId(
			"minecraft:stone", MULTIPLE, DEFAULT, "mixed", "default", "world", blockIcon(FALLBACK), "remembered", FALLBACK, FALLBACK::equals
		));
		assertEquals("remembered", WaypointIconDropdownService.currentBlockIconId(
			"minecraft:stone", MULTIPLE, DEFAULT, "mixed", "default", "", blockIcon(FALLBACK), "remembered", FALLBACK, FALLBACK::equals
		));
		assertEquals("minecraft:stone", WaypointIconDropdownService.currentBlockIconId(
			"minecraft:stone", MULTIPLE, DEFAULT, "mixed", "default", "", blockIcon("minecraft:stone"), "remembered", FALLBACK, FALLBACK::equals
		));
		assertEquals(FALLBACK, WaypointIconDropdownService.currentBlockIconId(
			"minecraft:stone", MULTIPLE, DEFAULT, "mixed", "default", "", blockIcon(""), "", FALLBACK, FALLBACK::equals
		));
	}

	private static IconElement blockIcon(String iconId) {
		IconElement icon = new IconElement();
		icon.source = IconElement.Source.BLOCK;
		icon.iconId = iconId;
		return icon;
	}

	private static Waypoint waypoint(Waypoint.Type type) {
		return new Waypoint("id-" + type, BlockPos.ZERO, "Waypoint", 0xFFFFFF, "minecraft:stone", false, type);
	}
}
