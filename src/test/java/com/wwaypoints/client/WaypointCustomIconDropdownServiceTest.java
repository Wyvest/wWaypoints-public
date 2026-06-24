package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.IconElement;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WaypointCustomIconDropdownServiceTest {
	private static final String MULTIPLE = "__multiple_custom__";

	@Test
	void pinnedCustomIconValuesPreferAvailablePinnedIconsAndKeepSelectedFirst() {
		assertEquals(
			List.of("selected.png", "pin-b.png", "pin-a.png"),
			WaypointCustomIconDropdownService.pinnedCustomIconValues(
				MULTIPLE,
				"selected.png",
				List.of("pin-a.png", "pin-b.png", "other.png"),
				List.of(" pin-b.png ", "missing.png", "pin-a.png", "pin-b.png")
			)
		);
	}

	@Test
	void pinnedCustomIconValuesFallBackToAllAvailableWhenNoPinnedIconsAreAvailable() {
		assertEquals(
			List.of("one.png", "two.png"),
			WaypointCustomIconDropdownService.pinnedCustomIconValues(
				MULTIPLE,
				"",
				List.of("one.png", "", "two.png"),
				List.of("missing.png")
			)
		);
		assertEquals(
			List.of(""),
			WaypointCustomIconDropdownService.pinnedCustomIconValues(MULTIPLE, "", List.of(), List.of())
		);
		assertEquals(
			List.of(MULTIPLE, "one.png"),
			WaypointCustomIconDropdownService.pinnedCustomIconValues(MULTIPLE, MULTIPLE, List.of("one.png"), List.of())
		);
	}

	@Test
	void customDropdownValueUsesMixedBulkSentinelBeforeCurrentFile() {
		assertEquals(MULTIPLE, WaypointCustomIconDropdownService.customDropdownValue(MULTIPLE, "one.png"));
		assertEquals("one.png", WaypointCustomIconDropdownService.customDropdownValue(null, "one.png"));
	}

	@Test
	void mixedBulkAndPreviewRotationIgnoreBlankPreviewNames() {
		assertNull(WaypointCustomIconDropdownService.mixedBulkDropdownValue(List.of("one.png"), MULTIPLE));
		assertEquals(MULTIPLE, WaypointCustomIconDropdownService.mixedBulkDropdownValue(List.of("one.png", ""), MULTIPLE));
		assertEquals("", WaypointCustomIconDropdownService.rotatingNonBlankValue(List.of("", " "), "", 0L));
		assertEquals("one.png", WaypointCustomIconDropdownService.rotatingNonBlankValue(List.of("", "one.png"), "", 0L));
		assertEquals("one.png", WaypointCustomIconDropdownService.rotatingNonBlankValue(List.of("one.png", "two.png"), "", 0L));
		assertEquals("two.png", WaypointCustomIconDropdownService.rotatingNonBlankValue(List.of("one.png", "two.png"), "", 1000L));
	}

	@Test
	void explicitBulkCustomIconFilesKeepBlankAndUniqueTrimmedNamesForNonFolders() {
		Waypoint first = waypoint(Waypoint.Type.NORMAL);
		Waypoint second = waypoint(Waypoint.Type.NORMAL);
		Waypoint third = waypoint(Waypoint.Type.CLUMP);
		Waypoint folder = waypoint(Waypoint.Type.FOLDER);
		assertEquals(
			List.of("one.png", "", "two.png"),
			WaypointCustomIconDropdownService.explicitBulkCustomIconFiles(
				List.of(first, folder, second, third),
				wp -> {
					if (wp == first) {
						return customIcon(" one.png ");
					}
					if (wp == second) {
						return blockIcon();
					}
					return customIcon("two.png");
				}
			)
		);
		assertTrue(WaypointCustomIconDropdownService.explicitBulkCustomIconFiles(List.of(folder), wp -> customIcon("one.png")).isEmpty());
	}

	private static IconElement customIcon(String name) {
		IconElement icon = new IconElement();
		icon.source = IconElement.Source.CUSTOM;
		icon.customIconFile = name;
		return icon;
	}

	private static IconElement blockIcon() {
		IconElement icon = new IconElement();
		icon.source = IconElement.Source.BLOCK;
		icon.iconId = "minecraft:stone";
		return icon;
	}

	private static Waypoint waypoint(Waypoint.Type type) {
		return new Waypoint("id-" + type, BlockPos.ZERO, "Waypoint", 0xFFFFFF, "minecraft:stone", false, type);
	}
}
