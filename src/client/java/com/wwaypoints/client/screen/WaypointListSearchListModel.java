package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;

final class WaypointListSearchListModel {
	@FunctionalInterface
	interface LabelFormatter {
		String format(Waypoint waypoint);
	}

	private WaypointListSearchListModel() {
	}

	static String currentSearchQuery(String searchValue) {
		return WaypointListRules.currentSearchQuery(searchValue);
	}

	static boolean isSearchActive(String searchValue) {
		return WaypointListRules.searchActive(searchValue);
	}

	static void applySearchFilter(WaypointManager manager, String searchValue, Set<String> filteredIds, LabelFormatter labelFormatter) {
		String query = currentSearchQuery(searchValue);
		List<Waypoint> results;
		if (query == null || query.isBlank()) {
			results = manager.getWaypoints();
		} else {
			String queryLower = query.toLowerCase(Locale.ROOT).trim();
			String queryNormalized = WaypointListRules.normalizeSearchText(queryLower);
			results = manager.getWaypoints()
				.stream()
				.filter(wp -> WaypointListRules.waypointMatchesSearchQuery(wp, queryLower, queryNormalized, labelFormatter.format(wp)))
				.toList();
		}

		filteredIds.clear();
		for (Waypoint wp : results) {
			if (wp.getType() == Waypoint.Type.NORMAL || wp.getType() == Waypoint.Type.CLUMP || wp.getType() == Waypoint.Type.GROUP || wp.getType() == Waypoint.Type.FOLDER) {
				filteredIds.add(wp.getId());
			}
		}
	}

	static void applySearchFilter(WaypointListScreen screen) {
		applySearchFilter(
			WaypointsClient.waypointManager,
			screen.searchBox != null ? screen.searchBox.getValue() : null,
			screen.filteredIds,
			waypoint -> WaypointListFormat.waypointLabel(waypoint, WaypointsClient.waypointManager)
		);
		if (screen.isSearchActive()) {
			forceOpenSearchResultContainers(screen);
		}
	}

	static void forceOpenSearchResultContainers(
		WaypointManager manager,
		Set<String> filteredIds,
		Set<String> closingFolderIds,
		Map<String, Boolean> folderAnimTargets,
		Map<String, Float> folderAnimProgress,
		Set<String> closingGroupIds,
		Map<String, Boolean> groupAnimTargets,
		Map<String, Float> groupAnimProgress
	) {
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint == null) {
				continue;
			}
			String id = waypoint.getId();
			if (id == null) {
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.FOLDER) {
				if (!filteredIds.contains(id) && !anyFolderMemberVisible(manager, filteredIds, id, true)) {
					continue;
				}
				closingFolderIds.remove(id);
				folderAnimTargets.remove(id);
				folderAnimProgress.put(id, 1.0f);
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.GROUP) {
				if (!filteredIds.contains(id) && !anyGroupMemberVisible(manager, filteredIds, id, true)) {
					continue;
				}
				closingGroupIds.remove(id);
				groupAnimTargets.remove(id);
				groupAnimProgress.put(id, 1.0f);
			}
		}
	}

	static void forceOpenSearchResultContainers(WaypointListScreen screen) {
		forceOpenSearchResultContainers(
			WaypointsClient.waypointManager,
			screen.filteredIds,
			screen.closingFolderIds,
			screen.folderAnimTargets,
			screen.folderAnimProgress,
			screen.closingGroupIds,
			screen.groupAnimTargets,
			screen.groupAnimProgress
		);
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
			screen.filteredIds,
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

	static boolean anyGroupMemberVisible(WaypointManager manager, Set<String> filteredIds, String groupId, boolean filterActive) {
		return WaypointListTreeModel.anyGroupMemberVisible(manager, filteredIds, groupId, filterActive);
	}

	static boolean anyFolderMemberVisible(WaypointManager manager, Set<String> filteredIds, String folderId, boolean filterActive) {
		return WaypointListTreeModel.anyFolderMemberVisible(manager, filteredIds, folderId, filterActive);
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







