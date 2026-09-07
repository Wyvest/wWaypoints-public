package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Function;

final class WaypointListKeyHandler {
	private WaypointListKeyHandler() {
	}

	static boolean keyPressed(WaypointListScreen screen, Minecraft minecraft, KeyEvent event, Function<KeyEvent, Boolean> superKeyPressed) {
		if (WaypointFolderKeybindCaptureController.handleKey(screen, event)) {
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && UiDropdown.isAnyMenuOpen()) {
			UiDropdown.closeAnyMenu();
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && screen.contextMenuOpen) {
			screen.closeContextMenu();
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && screen.selected == null && screen.isCreateDraftInProgress() && minecraft != null) {
			ScreenPopupHost.open(screen, new CreateExitConfirmScreen(screen));
			return true;
		}
		if (event != null && UiInputUtil.isCtrlDown() && event.key() == GLFW.GLFW_KEY_V && WaypointListCoordinateFields.focusedCoordinateFieldExists(screen)) {
			return WaypointListCoordinateFields.tryPasteIntoFocusedCoordinateField(screen);
		}
		if (screen.getFocused() instanceof EditBox && superKeyPressed.apply(event)) {
			return true;
		}
		if (event != null && UiInputUtil.isCtrlDown()) {
			if (event.key() == GLFW.GLFW_KEY_V) {
				if (screen.tryPasteCoordsIntoCreateDraftFromClipboard()) {
					return true;
				}
				if (screen.tryPasteCoordsIntoSelectedNormalFromClipboard()) {
					return true;
				}
				if (!screen.isAnyTextInputFocused() && screen.tryPasteImportFromClipboard()) {
					return true;
				}
			}
			if (!screen.isAnyTextInputFocused()) {
				if (event.key() == GLFW.GLFW_KEY_A) {
					screen.selectAllInScope();
					return true;
				}
				if (event.key() == GLFW.GLFW_KEY_X) {
					if (screen.cutSelectionToClipboard()) {
						return true;
					}
				}
				if (event.key() == GLFW.GLFW_KEY_C) {
					if (screen.copySelectionToClipboard()) {
						return true;
					}
				}
				if (event.key() == GLFW.GLFW_KEY_Z) {
					if (!screen.undoRedoHeld) {
						screen.undoRedoHeld = true;
						if (UiInputUtil.isShiftDown()) {
							screen.redo();
						} else {
							screen.undo();
						}
					}
					return true;
				}
			}
		}
		if (superKeyPressed.apply(event)) {
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_DELETE) {
			List<Waypoint> sel = !screen.multiSelectedIds.isEmpty()
				? WaypointMultiActionService.selectedWaypoints(screen.multiSelectedIds, WaypointsClient.waypointManager, screen.listEntries)
				: (screen.selected != null ? List.of(screen.selected) : List.of());
			screen.deleteSelection(sel);
			return true;
		}
		return false;
	}
}







