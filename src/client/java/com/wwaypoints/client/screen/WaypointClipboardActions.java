package com.wwaypoints.client.screen;

import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboardSelectionService;
import com.wwaypoints.client.WaypointManager;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

final class WaypointClipboardActions {
	private WaypointClipboardActions() {
	}

	static List<Waypoint> currentSelection(boolean hasMultiSelection, List<Waypoint> multiSelection, Waypoint selected) {
		if (hasMultiSelection) {
			return multiSelection;
		}
		if (selected != null) {
			return List.of(selected);
		}
		return List.of();
	}

	static WaypointClipboardSelectionService.Payload buildPayload(
		List<Waypoint> selection,
		List<Waypoint> waypoints,
		Map<String, ClumpData> clumpsById,
		Map<String, GroupData> groupsById,
		Map<String, FolderData> foldersById
	) {
		if (selection == null || selection.isEmpty()) {
			return null;
		}
		return WaypointClipboardSelectionService.buildPayload(selection, waypoints, clumpsById, groupsById, foldersById);
	}

	static WaypointClipboardSelectionService.Payload buildPayload(List<Waypoint> selection, WaypointManager manager) {
		if (selection == null || selection.isEmpty()) {
			return null;
		}
		return buildPayload(
			selection,
			manager.getInternal(),
			manager.getClumpsByIdInternal(),
			manager.getGroupsByIdInternal(),
			manager.getFoldersByIdInternal()
		);
	}

	static boolean copySelectionToClipboard(
		Minecraft minecraft,
		WaypointClipboardSelectionService.Payload payload,
		Runnable clearPendingCut,
		Consumer<String> showStatusToast
	) {
		if (payload == null) {
			return false;
		}
		try {
			minecraft.keyboardHandler.setClipboard(payload.json());
			clearPendingCut.run();
			showStatusToast.accept("Copied " + payload.count() + " waypoint" + (payload.count() == 1 ? "" : "s") + ".");
			return true;
		} catch (Exception e) {
			showStatusToast.accept("Clipboard copy failed.");
			return true;
		}
	}

	static boolean cutSelectionToClipboard(
		Minecraft minecraft,
		List<Waypoint> selection,
		List<Waypoint> expandedSelection,
		Predicate<List<Waypoint>> hasLocked,
		Supplier<WaypointClipboardSelectionService.Payload> payload,
		Runnable clearPendingCut,
		Consumer<List<Waypoint>> deleteSelection,
		Consumer<String> showStatusToast
	) {
		if (selection.isEmpty()) {
			return false;
		}
		if (hasLocked.test(expandedSelection)) {
			showStatusToast.accept("Cannot cut locked items.");
			return true;
		}
		WaypointClipboardSelectionService.Payload builtPayload = payload.get();
		if (builtPayload == null) {
			return false;
		}
		try {
			minecraft.keyboardHandler.setClipboard(builtPayload.json());
			showStatusToast.accept("Cut " + builtPayload.count() + " waypoint" + (builtPayload.count() == 1 ? "" : "s") + ".");
			clearPendingCut.run();
			deleteSelection.accept(expandedSelection);
			return true;
		} catch (Exception e) {
			showStatusToast.accept("Clipboard copy failed.");
			return true;
		}
	}

	static String coordinateString(Waypoint selected, BlockPos draftPosition, double[] selectedClumpAverage) {
		int x;
		String y;
		int z;
		if (selected == null) {
			if (draftPosition == null) {
				return null;
			}
			x = draftPosition.getX();
			y = Integer.toString(draftPosition.getY());
			z = draftPosition.getZ();
		} else if (selected.getType() == Waypoint.Type.CLUMP) {
			if (selectedClumpAverage != null) {
				x = (int)Math.round(selectedClumpAverage[0]);
				y = Integer.toString((int)Math.round(selectedClumpAverage[1]));
				z = (int)Math.round(selectedClumpAverage[2]);
			} else {
				x = selected.getX();
				y = Integer.toString(selected.getY());
				z = selected.getZ();
			}
		} else if (selected.getType() == Waypoint.Type.NORMAL) {
			x = selected.getX();
			y = selected.isDynamicY() ? selected.getDynamicYLabel() : Integer.toString(selected.getY());
			z = selected.getZ();
		} else {
			return null;
		}
		return x + " " + y + " " + z;
	}
}







