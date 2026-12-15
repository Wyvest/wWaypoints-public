package com.wwaypoints.client.screen;

import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointListTreeModelTest {
	@Test
	void rendersNestedFoldersOnceWithIncreasingIndent() {
		Waypoint outer = waypoint("outer", Waypoint.Type.FOLDER);
		Waypoint inner = waypoint("inner", Waypoint.Type.FOLDER);
		Waypoint item = waypoint("item", Waypoint.Type.NORMAL);
		Waypoint loose = waypoint("loose", Waypoint.Type.NORMAL);
		FolderData outerData = new FolderData("outer");
		outerData.addMember("loose");
		outerData.addMember("inner");
		FolderData innerData = new FolderData("inner");
		innerData.addMember("item");
		Map<String, FolderData> folders = new LinkedHashMap<>();
		folders.put("outer", outerData);
		folders.put("inner", innerData);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(outer, inner, item, loose), Map.of(), Map.of(), folders);

		List<ListEntry> entries = build(manager, Set.of());
		assertEquals(List.of("outer", "inner", "item", "loose"), entries.stream().map(e -> e.waypoint.getId()).toList());
		assertEquals(List.of(0, 1, 2, 1), entries.stream().map(e -> e.indent).toList());

		entries = build(manager, Set.of("inner"));
		assertEquals(List.of("outer", "inner", "loose"), entries.stream().map(e -> e.waypoint.getId()).toList());
	}

	@Test
	void proximityUsesOnlyVisibleMatchingMembersForTheCurrentSearchAndOrigin() {
		Waypoint folder = waypoint("folder", Waypoint.Type.FOLDER);
		Waypoint group = waypoint("group", Waypoint.Type.GROUP);
		Waypoint near = waypoint("near", Waypoint.Type.NORMAL);
		Waypoint far = waypoint("far", Waypoint.Type.NORMAL);
		Waypoint loose = waypoint("loose", Waypoint.Type.NORMAL);
		far.setPosition(new BlockPos(60, 0, 0));
		loose.setPosition(new BlockPos(10, 0, 0));
		GroupData groupData = new GroupData("group");
		groupData.addMember("near");
		groupData.addMember("far");
		FolderData folderData = new FolderData("folder");
		folderData.addMember("loose");
		folderData.addMember("group");
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(folder, group, near, far, loose), Map.of(),
			Map.of("group", groupData), Map.of("folder", folderData));

		var hits = Set.of("far", "loose");
		assertEquals(List.of("folder", "loose", "group", "far"), proximityHits(manager, hits, BlockPos.ZERO));
		assertEquals(List.of("folder", "group", "far", "loose"), proximityHits(manager, hits, far.getPosition()));
		hits = Set.of("near", "far", "loose");
		assertEquals(List.of("folder", "group", "near", "far", "loose"), proximityHits(manager, hits, BlockPos.ZERO));
		near.setHidden(true);
		assertEquals(List.of("folder", "loose", "group", "near", "far"), proximityHits(manager, hits, BlockPos.ZERO));
	}

	private static List<String> proximityHits(WaypointManager manager, Set<String> hits, BlockPos origin) {
		return entryIds(WaypointListTreeModel.buildEntries(manager, hits, Set.of("group"), Set.of("folder"),
			Set.of(), Set.of(), WaypointMenuNavigation.ScopeType.ROOT, null,
			true, true, false, origin, new double[3], null));
	}

	private static List<ListEntry> build(WaypointManager manager, Set<String> foldedFolders) {
		return WaypointListTreeModel.buildEntries(manager, Set.of("outer", "inner", "item", "loose"), Set.of(),
			foldedFolders, Set.of(), Set.of(), WaypointMenuNavigation.ScopeType.ROOT, null,
			false, false, false, BlockPos.ZERO, new double[3], null);
	}

	@Test
	void partySubtreeComesFirstInEverySortModeWithoutChangingSavedOrder() {
		WaypointManager manager = partyFixture();
		List<String> savedOrder = ids(manager.getWaypoints());
		for (int mode = 0; mode < 3; mode++) {
			var entries = buildParty(manager, Set.copyOf(savedOrder), Set.of(), false, mode);
			assertEquals(mode == 2
				? List.of("party", "child", "alpha", "ordinary", "loose")
				: List.of("party", "child", "ordinary", "alpha", "loose"), entryIds(entries));
			assertEquals(List.of(0, 1, 0, 0, 0), entries.stream().map(e -> e.indent).toList());
			assertEquals(savedOrder, ids(manager.getWaypoints()));
		}
	}

	@Test
	void partyPriorityPreservesFoldingAndSearchVisibility() {
		WaypointManager manager = partyFixture();
		Set<String> all = Set.copyOf(ids(manager.getWaypoints()));
		assertEquals(List.of("party", "ordinary", "alpha", "loose"),
			entryIds(buildParty(manager, all, Set.of("party"), false, 0)));
		// A matching child opens its Party ancestor even if the folder was folded.
		assertEquals(List.of("party", "child", "ordinary"),
			entryIds(buildParty(manager, Set.of("child", "ordinary"), Set.of("party"), true, 2)));
		assertEquals(List.of("ordinary"),
			entryIds(buildParty(manager, Set.of("ordinary"), Set.of(), true, 0)));
	}

	@Test
	void folderNamedPartyDoesNotGetPriorityWithoutPartyIdentity() {
		WaypointManager manager = partyFixture();
		var entries = WaypointListTreeModel.buildEntries(manager, Set.copyOf(ids(manager.getWaypoints())),
			Set.of(), Set.of(), Set.of(), Set.of(), WaypointMenuNavigation.ScopeType.ROOT, null,
			false, false, false, BlockPos.ZERO, new double[3], null);
		assertEquals(List.of("ordinary", "alpha", "party", "child", "loose"), entryIds(entries));
	}

	private static WaypointManager partyFixture() {
		Waypoint ordinary = waypoint("ordinary", Waypoint.Type.FOLDER);
		ordinary.setName("Party Folder");
		Waypoint alpha = waypoint("alpha", Waypoint.Type.FOLDER);
		Waypoint party = waypoint("party", Waypoint.Type.FOLDER);
		party.setName("Z renamed Party");
		Waypoint child = waypoint("child", Waypoint.Type.NORMAL);
		Waypoint loose = waypoint("loose", Waypoint.Type.NORMAL);
		FolderData partyData = new FolderData("party");
		partyData.addMember("child");
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(List.of(ordinary, alpha, party, child, loose), Map.of(), Map.of(),
			Map.of("party", partyData, "ordinary", new FolderData("ordinary"), "alpha", new FolderData("alpha")));
		return manager;
	}

	private static List<ListEntry> buildParty(WaypointManager manager, Set<String> filteredIds,
		Set<String> foldedFolders, boolean filterActive, int sortMode) {
		return WaypointListTreeModel.buildEntries(manager, filteredIds, Set.of(), foldedFolders, Set.of(),
			Set.of(), WaypointMenuNavigation.ScopeType.ROOT, null, filterActive, sortMode == 1, sortMode == 2,
			BlockPos.ZERO, new double[3], "party");
	}

	private static List<String> ids(List<Waypoint> waypoints) {
		return waypoints.stream().map(Waypoint::getId).toList();
	}

	private static List<String> entryIds(List<ListEntry> entries) {
		return entries.stream().map(e -> e.waypoint.getId()).toList();
	}

	private static Waypoint waypoint(String id, Waypoint.Type type) {
		return new Waypoint(id, BlockPos.ZERO, id, 0xFFFFFF, "minecraft:stone", false, type);
	}
}
