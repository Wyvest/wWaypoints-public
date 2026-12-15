package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListRulesTest {
	@Test
	void searchNormalizationKeepsOnlyLowercaseLettersAndDigits() {
		assertEquals("base42", WaypointListRules.normalizeSearchText(" Base #42! "));
		assertEquals("", WaypointListRules.normalizeSearchText(null));
		assertEquals("", WaypointListRules.normalizeSearchText(" -- "));
	}

	@Test
	void textSearchMatchesLiteralAndPunctuationNormalizedText() {
		assertTrue(WaypointListRules.textMatchesSearchQuery("Base Camp", "base", "base"));
		assertTrue(WaypointListRules.textMatchesSearchQuery("Base-Camp #42", "basecamp42", "basecamp42"));
		assertFalse(WaypointListRules.textMatchesSearchQuery("Base Camp", "mine", "mine"));
		assertFalse(WaypointListRules.textMatchesSearchQuery(null, "base", "base"));
	}

	@Test
	void waypointSearchMatchesNameFormattedLabelAndCoordinates() {
		Waypoint waypoint = new Waypoint("id", new BlockPos(12, 64, -9), "Home Base", 0x336699, "minecraft:stone", false, Waypoint.Type.NORMAL);

		assertTrue(WaypointListRules.waypointMatchesSearchQuery(waypoint, "home", "home", "ignored"));
		assertTrue(WaypointListRules.waypointMatchesSearchQuery(waypoint, "overworld", "overworld", "Overworld / Home"));
		assertTrue(WaypointListRules.waypointMatchesSearchQuery(waypoint, "12,64,-9", "12649", "ignored"));
		assertTrue(WaypointListRules.waypointMatchesSearchQuery(waypoint, "12649", "12649", "ignored"));
		assertFalse(WaypointListRules.waypointMatchesSearchQuery(waypoint, "nether", "nether", "ignored"));
		assertFalse(WaypointListRules.waypointMatchesSearchQuery(null, "home", "home", "Home"));

		waypoint.setDynamicY(true);
		waypoint.setDynamicYOffset(-1);
		assertTrue(WaypointListRules.waypointMatchesSearchQuery(waypoint, "12,~-1,-9", "1219", "ignored"));
	}

	@Test
	void naturalCompareSortsEmbeddedNumbersNumerically() {
		assertEquals(-1, Integer.signum(WaypointListRules.compareNaturalText("Point 2", "Point 10")));
		assertEquals(1, Integer.signum(WaypointListRules.compareNaturalText("Point 10", "Point 2")));
		assertEquals(0, Integer.signum(WaypointListRules.compareNaturalText("Alpha", "alpha")));
	}

	@Test
	void alphabeticalSortKeepsMenuOrderingRules() {
		Waypoint empty = waypoint("4", "");
		Waypoint point10 = waypoint("3", "Point 10");
		Waypoint point2b = waypoint("2", "Point 2");
		Waypoint point2a = waypoint("1", "Point 2");

		List<Waypoint> sorted = List.of(point10, point2b, empty, point2a).stream()
			.sorted(WaypointListRules.alphabeticalComparator()).toList();

		assertEquals(List.of(empty, point2a, point2b, point10), sorted);
	}

	@Test
	void displayAndLabelDefaultsMatchMenuBehavior() {
		assertEquals(Waypoint.DisplayMode.BOTH, WaypointListRules.normalizeDisplayMode(null));
		assertEquals(Waypoint.DisplayMode.HIDDEN, WaypointListRules.normalizeDisplayMode(Waypoint.DisplayMode.HIDDEN));
		assertEquals(Waypoint.LabelType.INITIAL, WaypointListRules.normalizeLabelType(null));
		assertEquals(Waypoint.LabelType.INITIAL, WaypointListRules.normalizeLabelType(Waypoint.LabelType.NONE));
		assertEquals(Waypoint.DisplayMode.LABEL_ONLY, WaypointListRules.displayModeFromBooleans(true, false));
		assertEquals(Waypoint.DisplayMode.BLOCK_ONLY, WaypointListRules.displayModeFromBooleans(false, true));
		assertEquals(Waypoint.DisplayMode.HIDDEN, WaypointListRules.displayModeFromBooleans(false, false));
	}

	@Test
	void dragStartBoundaryPreservesRightSideControlDeadZone() {
		assertTrue(WaypointListRules.isDragStartAllowed(171.0, 100, 100));
		assertFalse(WaypointListRules.isDragStartAllowed(173.0, 100, 100));
	}

	@Test
	void foldControlClickNeverArmsListDrag() {
		assertTrue(WaypointListRules.shouldArmListDrag(true, false, false, true));
		assertFalse(WaypointListRules.shouldArmListDrag(true, false, true, true));
		assertFalse(WaypointListRules.shouldArmListDrag(true, true, false, true));
		assertFalse(WaypointListRules.shouldArmListDrag(false, false, false, true));
	}

	@Test
	void blankListClickIsConsumedWithoutSuppressingIntentionalMarqueeDrag() {
		assertTrue(WaypointListRules.isBlankListClickRelease(true, 0));
		assertFalse(WaypointListRules.isBlankListClickRelease(false, 0));
		assertFalse(WaypointListRules.isBlankListClickRelease(true, 1));
		assertFalse(WaypointListRules.shouldStartBlankListMarquee(true, 100, 100, 102, 101));
		assertTrue(WaypointListRules.shouldStartBlankListMarquee(true, 100, 100, 103, 101));
	}

	@Test
	void nestedUntargetedDropMovesToRootOnlyFromEmptyOrOutsideListSpace() {
		assertTrue(WaypointListRules.shouldMoveUntargetedDropToRoot(true, true, true));
		assertTrue(WaypointListRules.shouldMoveUntargetedDropToRoot(true, false, false));
		assertFalse(WaypointListRules.shouldMoveUntargetedDropToRoot(true, false, true));
		assertFalse(WaypointListRules.shouldMoveUntargetedDropToRoot(false, true, true));
		assertFalse(WaypointListRules.shouldMoveUntargetedDropToRoot(false, false, false));
	}

	@Test
	void dragOutOfContainerUsesIndentBoundary() {
		assertFalse(WaypointListRules.isDragOutOfContainer(115.0, 100, 8, 2, false));
		assertFalse(WaypointListRules.isDragOutOfContainer(115.0, 100, 8, 0, true));
		assertTrue(WaypointListRules.isDragOutOfContainer(125.0, 100, 8, 2, true));
		assertFalse(WaypointListRules.isDragOutOfContainer(126.0, 100, 8, 2, true));
	}

	@Test
	void waypointInitialAndTemplateBaseStayStable() {
		Waypoint waypoint = new Waypoint("id", new BlockPos(1, 2, 3), " delta", 0x336699, "minecraft:stone", false, Waypoint.Type.NORMAL);

		assertEquals("D", WaypointListRules.initialFor(waypoint));
		assertEquals("W", WaypointListRules.initialFor(null));
		assertEquals("Group", WaypointListRules.stripTrailingCountSuffix("Group (12)"));
		assertEquals("Group (east)", WaypointListRules.stripTrailingCountSuffix("Group (east)"));
	}

	private static Waypoint waypoint(String id, String name) {
		return new Waypoint(id, BlockPos.ZERO, name, 0xFFFFFF, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}
}
