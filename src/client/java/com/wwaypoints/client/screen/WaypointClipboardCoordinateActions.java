package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointCoordinateClipboardParser;
import com.wwaypoints.client.WaypointManager;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;

final class WaypointClipboardCoordinateActions {
	private WaypointClipboardCoordinateActions() {
	}

	static void copySelectedCoords(
		Minecraft minecraft,
		Waypoint selected,
		int multiSelectedCount,
		Supplier<BlockPos> draftPosition,
		WaypointManager manager,
		Consumer<String> showStatusToast
	) {
		if (minecraft == null) {
			return;
		}
		if (multiSelectedCount > 1) {
			return;
		}
		BlockPos draft = null;
		double[] selectedClumpAverage = null;
		if (selected == null) {
			draft = draftPosition.get();
			if (draft == null) {
				showStatusToast.accept("Enter coordinates first.");
				return;
			}
		} else if (selected.getType() == Waypoint.Type.CLUMP) {
			selectedClumpAverage = manager.clumpAverage(selected.getId());
		}
		String coords = WaypointClipboardActions.coordinateString(selected, draft, selectedClumpAverage);
		if (coords == null) {
			return;
		}
		try {
			minecraft.keyboardHandler.setClipboard(coords);
			showStatusToast.accept("Copied coords.");
		} catch (Exception e) {
			showStatusToast.accept("Clipboard copy failed.");
		}
	}

	static boolean pasteIntoCreateDraft(
		Minecraft minecraft,
		Waypoint selected,
		EditBox nameField,
		EditBox xField,
		EditBox yField,
		EditBox zField,
		WaypointManager manager,
		Consumer<Boolean> setSuppressFieldUpdates,
		Runnable updateActionButtons,
		Consumer<String> showStatusToast
	) {
		if (minecraft == null || selected != null) {
			return false;
		}
		if (nameField == null || xField == null || yField == null || zField == null) {
			return false;
		}
		if (!WidgetVisibility.get(nameField) || !WidgetVisibility.get(xField) || !WidgetVisibility.get(yField) || !WidgetVisibility.get(zField)) {
			return false;
		}

		String text;
		try {
			text = minecraft.keyboardHandler.getClipboard();
		} catch (Exception e) {
			return false;
		}
		WaypointCoordinateClipboardParser.Parsed parsed = WaypointCoordinateClipboardParser.parse(text);
		if (parsed == null) {
			return false;
		}
		BlockPos newPos = parsed.position();
		// A height that follows the player has no fixed block yet, and Create checks the final one.
		Waypoint occupied = parsed.dynamicY() ? null : manager.getWaypointAt(newPos);
		if (occupied != null && occupied.getId() != null) {
			showStatusToast.accept("That location already has a waypoint.");
			return true;
		}

		String nameCandidate = parsed.namePrefix();
		if (nameCandidate.isEmpty()) {
			nameCandidate = "Pasted Waypoint";
		}

		setSuppressFieldUpdates.accept(true);
		nameField.setValue(nameCandidate);
		xField.setValue(Integer.toString(newPos.getX()));
		yField.setValue(yFieldValue(parsed));
		zField.setValue(Integer.toString(newPos.getZ()));
		setSuppressFieldUpdates.accept(false);

		updateActionButtons.run();
		showStatusToast.accept("Pasted coords.");
		return true;
	}

	private static String yFieldValue(WaypointCoordinateClipboardParser.Parsed parsed) {
		return parsed.dynamicY()
			? WaypointListCoordinateFields.formatDynamicYValue(parsed.dynamicYOffset())
			: Integer.toString(parsed.position().getY());
	}

	static boolean pasteIntoSelectedNormal(
		Minecraft minecraft,
		Waypoint selected,
		int multiSelectedCount,
		BooleanSupplier isSelectedLockedIncludingContainers,
		Supplier<String> lockedEditTooltip,
		EditBox nameField,
		EditBox xField,
		EditBox yField,
		EditBox zField,
		WaypointManager manager,
		Runnable pushUndoStateForEdit,
		Runnable markDirty,
		Consumer<Boolean> setSuppressFieldUpdates,
		Runnable updateActionButtons,
		Runnable rebuildList,
		Consumer<String> showStatusToast
	) {
		if (minecraft == null || selected == null) {
			return false;
		}
		if (selected.getType() != Waypoint.Type.NORMAL) {
			return false;
		}
		if (multiSelectedCount > 1) {
			return false;
		}
		if (isSelectedLockedIncludingContainers.getAsBoolean()) {
			showStatusToast.accept(lockedEditTooltip.get());
			return true;
		}

		String text;
		try {
			text = minecraft.keyboardHandler.getClipboard();
		} catch (Exception e) {
			return false;
		}
		WaypointCoordinateClipboardParser.Parsed parsed = WaypointCoordinateClipboardParser.parse(text);
		if (parsed == null) {
			return false;
		}
		BlockPos newPos = parsed.positionAt(selected.getY());
		Waypoint occupied = manager.getWaypointAt(newPos);
		if (occupied != null && occupied.getId() != null && !occupied.getId().equals(selected.getId())) {
			showStatusToast.accept("That location already has a waypoint.");
			return true;
		}

		String nameCandidate = parsed.namePrefix();
		String priorName = selected.getName() != null ? selected.getName().trim() : "";
		boolean changeName = !nameCandidate.isEmpty() && !nameCandidate.equals(priorName);
		boolean changePos = !newPos.equals(selected.getPosition());
		double dynamicYOffset = parsed.dynamicY() ? parsed.dynamicYOffset() : 0.0;
		boolean changeDynamicY = selected.isDynamicY() != parsed.dynamicY()
			|| parsed.dynamicY() && Double.compare(selected.getDynamicYOffset(), dynamicYOffset) != 0;

		if (changeName || changePos || changeDynamicY) {
			pushUndoStateForEdit.run();
			if (changeName) {
				selected.setName(nameCandidate);
			}
			if (changePos) {
				selected.setPosition(newPos);
			}
			if (changeDynamicY) {
				selected.setDynamicY(parsed.dynamicY());
				selected.setDynamicYOffset(dynamicYOffset);
			}
			markDirty.run();
		}

		setSuppressFieldUpdates.accept(true);
		if (changeName && nameField != null) {
			nameField.setValue(nameCandidate);
		}
		if (xField != null) xField.setValue(Integer.toString(newPos.getX()));
		if (yField != null) yField.setValue(yFieldValue(parsed));
		if (zField != null) zField.setValue(Integer.toString(newPos.getZ()));
		setSuppressFieldUpdates.accept(false);

		updateActionButtons.run();
		rebuildList.run();
		showStatusToast.accept("Pasted coords.");
		return true;
	}
}







