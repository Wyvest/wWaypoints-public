package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboard;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointMenuNavigation;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;

final class WaypointClipboardImportActions {
	private WaypointClipboardImportActions() {
	}

	static int importParsed(
		WaypointClipboard.Parsed parsed,
		boolean applyCut,
		WaypointManager manager,
		Supplier<WaypointMenuNavigation.State> nav,
		String pendingCutClipboard,
		Set<String> pendingCutIds,
		Runnable clearPendingCut,
		Runnable pushUndoState,
		Runnable applySearchFilter,
		Set<String> multiSelectedIds,
		Runnable updateActionButtons,
		Runnable rebuildList,
		Runnable requestRefresh,
		Consumer<String> showStatusToast
	) {
		if (parsed == null || parsed.waypoints() == null || parsed.waypoints().isEmpty()) {
			return 0;
		}
		ClipboardImportBatch batch = WaypointClipboardImportService.prepareBatch(parsed, manager);
		if (batch.imported.isEmpty()) {
			if (batch.skippedOverlapCount > 0) {
				showOverlapSkippedToast(batch.skippedOverlapCount, showStatusToast);
			}
			return 0;
		}

		// Recording an undo step clears Redo, so only do it once something will be pasted.
		pushUndoState.run();
		manager.replaceAll(batch.newWaypoints, batch.newClumps, batch.newGroups, batch.newFolders);
		attachImportedWaypointsToActiveScope(manager, batch.imported, nav);
		if (WaypointClipboardImportService.removePendingCutSources(manager, applyCut, pendingCutClipboard, pendingCutIds)) {
			clearPendingCut.run();
		}
		finishClipboardImport(batch, applySearchFilter, multiSelectedIds, updateActionButtons, rebuildList, requestRefresh, showStatusToast);
		return batch.imported.size();
	}

	static boolean tryPasteImportFromClipboard(WaypointListScreen screen) {
		Minecraft minecraft = screen.minecraftClient();
		if (minecraft == null) {
			return false;
		}
		String text;
		try {
			text = minecraft.keyboardHandler.getClipboard();
		} catch (Exception e) {
			screen.showStatusToast("Clipboard read failed.");
			return true;
		}
		if (screen.pendingCutClipboard != null && !screen.pendingCutClipboard.equals(text)) {
			screen.pendingCutClipboard = null;
			screen.pendingCutIds.clear();
		}
		WaypointClipboard.Parsed parsed = WaypointClipboard.parse(text);
		if (parsed == null || parsed.waypoints() == null || parsed.waypoints().isEmpty()) {
			return false;
		}
		boolean applyCut = screen.pendingCutClipboard != null && screen.pendingCutClipboard.equals(text);
		int imported = importParsed(
			parsed,
			applyCut,
			WaypointsClient.waypointManager,
			screen::nav,
			screen.pendingCutClipboard,
			screen.pendingCutIds,
			() -> {
				screen.pendingCutClipboard = null;
				screen.pendingCutIds.clear();
			},
			screen::pushUndoState,
			screen::applySearchFilter,
			screen.multiSelectedIds,
			screen::updateActionButtons,
			screen::rebuildList,
			screen::requestRefresh,
			screen::showStatusToast
		);
		if (imported > 0) {
			screen.showStatusToast("Imported " + imported + " waypoint" + (imported == 1 ? "" : "s") + ".");
		} else {
			screen.showStatusToast("Import failed.");
		}
		return true;
	}

	private static void attachImportedWaypointsToActiveScope(
		WaypointManager manager,
		java.util.List<Waypoint> imported,
		Supplier<WaypointMenuNavigation.State> nav
	) {
		WaypointMenuNavigation.State state = nav.get();
		WaypointMenuNavigation.ScopeType scope = state != null ? state.activeType() : WaypointMenuNavigation.ScopeType.ROOT;
		String scopeId = state != null ? state.activeId() : null;
		WaypointClipboardImportService.attachImportedToScope(manager, imported, scope, scopeId);
	}

	private static void finishClipboardImport(
		ClipboardImportBatch batch,
		Runnable applySearchFilter,
		Set<String> multiSelectedIds,
		Runnable updateActionButtons,
		Runnable rebuildList,
		Runnable requestRefresh,
		Consumer<String> showStatusToast
	) {
		WaypointsClient.saveWaypoints();
		applySearchFilter.run();
		if (batch.skippedOverlapCount > 0) {
			showOverlapSkippedToast(batch.skippedOverlapCount, showStatusToast);
		}

		multiSelectedIds.clear();
		for (Waypoint waypoint : batch.imported) {
			if (waypoint != null) {
				multiSelectedIds.add(waypoint.getId());
			}
		}
		updateActionButtons.run();
		rebuildList.run();
		requestRefresh.run();
	}

	private static void showOverlapSkippedToast(int count, Consumer<String> showStatusToast) {
		showStatusToast.accept("Skipped " + count + " overlapping waypoint" + (count == 1 ? "" : "s") + ".");
	}
}







