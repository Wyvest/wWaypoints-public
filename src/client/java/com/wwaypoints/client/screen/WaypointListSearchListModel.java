package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;

final class WaypointListSearchListModel {
	private WaypointListSearchListModel() {
	}

	static boolean isSearchActive(String searchValue) {
		return WaypointListRules.searchActive(searchValue);
	}

	static void onSearchChanged(WaypointListScreen screen) {
		screen.searchEditIds.clear();
		screen.applySearchFilter();
		screen.rebuildList();
		WaypointListSelectionController.reconcileVisibleSelection(screen);
		screen.updateFolderToggleButtonState();
	}

	static void refreshEditedRows(WaypointListScreen screen) {
		if (screen.isSearchActive()) {
			screen.applySearchFilter();
			if (screen.selected != null) screen.searchEditIds.add(screen.selected.getId());
			screen.searchEditIds.addAll(screen.multiSelectedIds);
		}
		screen.rebuildList();
	}

	// Replacing the entire name briefly makes it empty. Keep editing the same row until the
	// selection or query changes, without broadening Select All or keyboard search results.
	static Set<String> displayedIds(Set<String> matches, Set<String> edits, String primary, Set<String> selected) {
		if (edits.isEmpty()) return matches;
		edits.removeIf(id -> !id.equals(primary) && !selected.contains(id));
		if (matches.containsAll(edits)) return matches;
		Set<String> displayed = new HashSet<>(matches);
		displayed.addAll(edits);
		return displayed;
	}

	static void applySearchFilter(WaypointListScreen screen) {
		screen.searchIndex.filter(WaypointsClient.waypointManager,
			screen.searchBox != null ? screen.searchBox.getValue() : null, screen.filteredIds);
		// A search shows the matching branches without changing their saved fold state.
		if (screen.isSearchActive()) screen.resetFoldAnimations();
	}

	static List<ListEntry> buildListEntries(
		WaypointManager manager,
		Set<String> filteredIds,
		Set<String> foldedGroupIds,
		Set<String> foldedFolderIds,
		Set<String> closingGroupIds,
		Set<String> closingFolderIds,
		WaypointMenuNavigation.ScopeType scope,
		String scopeId,
		boolean filterActive,
		boolean proximitySort,
		boolean alphabeticalSort,
		BlockPos playerPos,
		double[] clumpAverage
	) {
		var party = com.wwaypoints.client.sharing.PartySyncService.get().snapshot();
		return WaypointListTreeModel.buildEntries(
			manager,
			filteredIds,
			foldedGroupIds,
			foldedFolderIds,
			closingGroupIds,
			closingFolderIds,
			scope,
			scopeId,
			filterActive,
			proximitySort,
			alphabeticalSort,
			playerPos,
			clumpAverage,
			party.present() ? party.localFolderId() : null
		);
	}

	static List<ListEntry> buildListEntries(WaypointListScreen screen) {
		boolean filterActive = screen.searchBox != null && !screen.searchBox.getValue().isBlank();
		boolean proximitySort = screen.currentSortOrder() == ModConfig.WaypointMenuSortOrder.PROXIMITY;
		boolean alphabeticalSort = screen.currentSortOrder() == ModConfig.WaypointMenuSortOrder.ALPHABETICAL;
		BlockPos playerPos = currentPlayerPos(screen);
		WaypointMenuNavigation.State navigation = screen.nav();
		if (navigation != null && navigation.sanitize(WaypointsClient.waypointManager)) {
			WaypointsClient.saveWaypoints();
			screen.updateBackButtonState();
			screen.updateFolderToggleButtonState();
		}

		WaypointMenuNavigation.ScopeType scope = navigation != null ? navigation.activeType() : WaypointMenuNavigation.ScopeType.ROOT;
		String scopeId = navigation != null ? navigation.activeId() : null;
		return buildListEntries(
			WaypointsClient.waypointManager,
			displayedIds(screen.filteredIds, screen.searchEditIds,
				screen.selected == null ? null : screen.selected.getId(), screen.multiSelectedIds),
			screen.foldedGroupIds,
			screen.foldedFolderIds,
			screen.closingGroupIds,
			screen.closingFolderIds,
			scope,
			scopeId,
			filterActive,
			proximitySort,
			alphabeticalSort,
			playerPos,
			screen.tmpClumpAvg
		);
	}

	private static BlockPos currentPlayerPos(WaypointListScreen screen) {
		if (screen.client() == null || screen.client().player == null) {
			return BlockPos.ZERO;
		}
		return screen.client().player.blockPosition();
	}

	static boolean shouldRefreshAfterNameEdit(ModConfig.WaypointMenuSortOrder sortOrder, String searchValue) {
		return WaypointListRules.shouldRefreshAfterNameEdit(sortOrder, searchValue);
	}

	static String sortOverrideWarningMessage(ModConfig.WaypointMenuSortOrder order) {
		String label = switch (order) {
			case ALPHABETICAL -> "Alphabetical";
			case CUSTOM -> "Custom";
			default -> "Proximity";
		};
		return "List is sorted by " + label + ". Switch to Custom sort to reorder.";
	}
}







