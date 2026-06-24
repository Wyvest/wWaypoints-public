package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointListRulesTest {
	@Test
	void searchNormalizationKeepsOnlyLowercaseLettersAndDigits() {
		assertEquals("base42", WaypointListRules.normalizeSearchText(" Base #42! "));
		assertEquals("", WaypointListRules.normalizeSearchText(null));
		assertEquals("", WaypointListRules.normalizeSearchText(" -- "));
	}

	@Test
	void naturalCompareSortsEmbeddedNumbersNumerically() {
		assertEquals(-1, Integer.signum(WaypointListRules.compareNaturalText("Point 2", "Point 10")));
		assertEquals(1, Integer.signum(WaypointListRules.compareNaturalText("Point 10", "Point 2")));
		assertEquals(0, Integer.signum(WaypointListRules.compareNaturalText("Alpha", "alpha")));
	}

	@Test
	void displayAndLabelDefaultsMatchMenuBehavior() {
		assertEquals(Waypoint.DisplayMode.BOTH, WaypointListRules.normalizeDisplayMode(null));
		assertEquals(Waypoint.DisplayMode.BOTH, WaypointListRules.normalizeDisplayMode(Waypoint.DisplayMode.HIDDEN));
		assertEquals(Waypoint.LabelType.INITIAL, WaypointListRules.normalizeLabelType(null));
		assertEquals(Waypoint.LabelType.INITIAL, WaypointListRules.normalizeLabelType(Waypoint.LabelType.NONE));
		assertEquals(Waypoint.DisplayMode.LABEL_ONLY, WaypointListRules.displayModeFromBooleans(true, false));
		assertEquals(Waypoint.DisplayMode.BLOCK_ONLY, WaypointListRules.displayModeFromBooleans(false, true));
		assertEquals(Waypoint.DisplayMode.HIDDEN, WaypointListRules.displayModeFromBooleans(false, false));
	}

	@Test
	void waypointInitialAndTemplateBaseStayStable() {
		Waypoint waypoint = new Waypoint("id", new BlockPos(1, 2, 3), " delta", 0x336699, "minecraft:stone", false, Waypoint.Type.NORMAL);

		assertEquals("D", WaypointListRules.initialFor(waypoint));
		assertEquals("W", WaypointListRules.initialFor(null));
		assertEquals("Group", WaypointListRules.stripTrailingCountSuffix("Group (12)"));
		assertEquals("Group (east)", WaypointListRules.stripTrailingCountSuffix("Group (east)"));
	}
}
