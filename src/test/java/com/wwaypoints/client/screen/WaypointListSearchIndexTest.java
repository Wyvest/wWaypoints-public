package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListSearchIndexTest {
	private final WaypointListSearchIndex index = new WaypointListSearchIndex();
	private final WaypointManager manager = new WaypointManager();
	private final Set<String> results = new HashSet<>();

	@Test
	void agreesWithDirectMatchingAcrossLiteralNormalizedAndCoordinateQueries() {
		Waypoint dynamic = point("one", "  İSTANBUL #5  ");
		dynamic.setDynamicY(true);
		dynamic.setDynamicYOffset(-2.5);
		Waypoint small = point("small", "À");
		small.setDynamicY(true);
		small.setDynamicYOffset(1.0E-5);
		Waypoint clump = new Waypoint("blocks", BlockPos.ZERO, "", 0, null, false, Waypoint.Type.CLUMP);
		manager.replaceAll(List.of(dynamic, small, point("two", "Café-東京"), point("three", ""), clump),
			Map.of("blocks", new ClumpData("blocks")));
		for (String query : List.of("İ", "ist", "CAFÉ", "café東", "東京", "club", "(Clump)", " ~-2.5 ",
			"i", "À", "1", ".", "9", ",", ",~", ", ~", ",~1.0e-5", "e-5,-9", "-", "#5", "512", "51225", "東京12", "(12,", "12,64,-9", "64-9", "×", "none")) {
			String lower = query.trim().toLowerCase(Locale.ROOT);
			String normalized = WaypointListRules.normalizeSearchText(lower);
			Set<String> expected = new HashSet<>();
			for (Waypoint point : manager.getWaypoints()) {
				if (WaypointListRules.waypointMatchesSearchQuery(point, lower, normalized,
					WaypointListFormat.waypointLabel(point, manager))) expected.add(point.getId());
			}
			index.filter(manager, query, results);
			assertEquals(expected, results, query);
		}
	}

	@Test
	void identifiesDuplicateTextWithoutSkippingExplicitRefreshes() {
		Waypoint point = point("b", "Base");
		manager.replaceAll(List.of(point), Map.of());
		assertFalse(index.filteredText("Base"));
		assertMatches("Base", "b");
		assertTrue(index.filteredText("Base"));
		assertFalse(index.filteredText("base"));
		assertFalse(index.filteredText("Base "));
		point.setName("Garden");
		assertMatches("Base");
		assertMatches("", "b");
		assertTrue(index.filteredText(""));
		assertFalse(index.filteredText("Base"));
	}

	@Test
	void rechecksInputsAfterEditsReorderingReplacementAndClearing() {
		Waypoint a = point("a", "Mine");
		Waypoint b = point("b", "House");
		manager.replaceAll(List.of(a, b), Map.of());
		assertMatches("mine", "a");
		a.setName("Spawn");
		assertMatches("mine");
		assertMatches("spawn", "a");
		a.setPosition(new BlockPos(79, 72, 3));
		assertMatches("79723", "a");
		a.setDynamicY(true);
		assertMatches("79723");
		assertMatches("~", "a");
		a.setDynamicYOffset(6);
		assertMatches("7963", "a");
		manager.replaceAll(List.of(b, a), Map.of());
		assertMatches("7963", "a");
		manager.replaceAll(List.of(point("a", "Village"), point("b", "Mine")), Map.of());
		assertMatches("7963");
		assertMatches("mine", "b");
		assertMatches(" ", "a", "b");
		manager.replaceAll(List.of(a), Map.of());
		assertMatches("spawn", "a");
	}

	private void assertMatches(String query, String... ids) {
		index.filter(manager, query, results);
		assertEquals(Set.of(ids), results, query);
	}

	private static Waypoint point(String id, String name) {
		return new Waypoint(id, new BlockPos(12, 64, -9), name, 0, null, false, Waypoint.Type.NORMAL);
	}
}
