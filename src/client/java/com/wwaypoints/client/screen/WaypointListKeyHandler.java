package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Set;
import java.util.function.Function;

final class WaypointListKeyHandler {
	private WaypointListKeyHandler() {
	}

	static boolean keyPressed(WaypointListScreen screen, Minecraft minecraft, KeyEvent event, Function<KeyEvent, Boolean> superKeyPressed) {
		if (WaypointListTickController.refreshIfSelectionReplaced(screen)) return true;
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
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && screen.colorPickerExpanded && !screen.colorPickerClosing) {
			WaypointListColorPickerController.closeExpandedColorPicker(screen);
			WaypointListColorPickerController.closeColorPresetEditor(screen);
			return true;
		}
		if (UiInlineNumberInput.handleFocusedKey(screen, event)) return true;
		if (handleSearchKey(screen, event)) return true;
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && screen.selected == null && screen.isCreateDraftInProgress() && minecraft != null) {
			ScreenPopupHost.open(screen, new CreateExitConfirmScreen(screen));
			return true;
		}
		if (event != null && UiInputUtil.isCtrlDown() && event.key() == GLFW.GLFW_KEY_V && WaypointListCoordinateFields.focusedCoordinateFieldExists(screen)) {
			return WaypointListCoordinateFields.tryPasteIntoFocusedCoordinateField(screen);
		}
		if (event != null && moveInList(screen, event.key())) return true;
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
		if (event != null && event.key() == GLFW.GLFW_KEY_DELETE && !screen.isAnyTextInputFocused()) {
			List<Waypoint> sel = !screen.multiSelectedIds.isEmpty()
				? WaypointMultiActionService.selectedWaypoints(screen.multiSelectedIds, WaypointsClient.waypointManager, screen.listEntries)
				: (screen.selected != null ? List.of(screen.selected) : List.of());
			screen.deleteSelection(sel);
			return true;
		}
		return false;
	}

	static boolean handleSearchKey(WaypointListScreen screen, KeyEvent event) {
		EditBox search = screen.searchBox;
		if (event == null || search == null || !WidgetVisibility.get(search) || !search.active || screen.listHeight <= 0) return false;
		boolean find = event.key() == GLFW.GLFW_KEY_F;
		boolean enter = event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER;
		if (!find && !(enter && search.isFocused() && screen.isSearchActive())) return false;
		if (screen.contextMenuOpen || screen.colorPickerExpanded || screen.draggingActive
			|| screen.marqueeActive || UiDropdown.isAnyMenuOpen()) return false;
		//? if >=26.3 {
		/*if (UiInputUtil.isShiftDown() || UiInputUtil.isAltDown() || UiInputUtil.isCtrlDown() != find) return false;
		*///?} else {
		int modifiers = event.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER);
		if (modifiers != (find ? GLFW.GLFW_MOD_CONTROL : 0)) return false;
		//?}
		if (find) {
			screen.clearTextInputFocus();
			screen.setFocused(search);
			search.setFocused(true);
			search.setCursorPosition(search.getValue().length());
			search.setHighlightPos(0);
			return true;
		}
		if (WaypointListCreateActions.searchWouldDiscardDraft(screen)) return true;
		int hit = firstSearchMatch(screen.listEntries, screen.filteredIds);
		if (hit >= 0) {
			Waypoint waypoint = screen.listEntries.get(hit).waypoint;
			selectRow(screen, waypoint, hit);
			if (screen instanceof WaypointMapListPanel panel) panel.focusOnMap(waypoint);
		}
		return true;
	}

	static int firstSearchMatch(List<ListEntry> entries, Set<String> hits) {
		for (int i = 0; i < entries.size(); i++) {
			Waypoint point = entries.get(i).waypoint;
			if (point != null && hits.contains(point.getId())) return i;
		}
		return -1;
	}

	private static boolean moveInList(WaypointListScreen screen, int key) {
		boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
		int direction = key == GLFW.GLFW_KEY_UP ? -1 : key == GLFW.GLFW_KEY_DOWN ? 1 : 0;
		boolean fromField = direction > 0 && !WaypointListCreateActions.searchWouldDiscardDraft(screen) && (screen.getFocused() == screen.searchBox
			|| screen.getFocused() == screen.nameField && screen.selected == null);
		if ((!enter && direction == 0) || screen.getFocused() != null && !fromField || screen.listHeight <= 0
			|| screen.contextMenuOpen || screen.colorPickerExpanded || screen.draggingActive
			|| UiInputUtil.isShiftDown() || UiInputUtil.isCtrlDown() || UiInputUtil.isAltDown()) return false;

		screen.ensureLayoutCache();
		int size = screen.listEntries.size();
		int selectedIndex = -1;
		for (int i = 0; i < size; i++) {
			Waypoint waypoint = screen.listEntries.get(i).waypoint;
			if (waypoint != null && screen.selected != null && waypoint.getId().equals(screen.selected.getId())) {
				selectedIndex = i;
				break;
			}
		}
		if (enter) return selectedIndex >= 0 && screen.multiSelectedIds.size() <= 1
			&& screen.handleListEntryDoubleClick(screen.listEntries.get(selectedIndex));

		int start = selectedIndex < 0 ? (direction > 0 ? 0 : size - 1) : selectedIndex + direction;
		for (int i = start; i >= 0 && i < size; i += direction) {
			ListEntry entry = screen.listEntries.get(i);
			if (entry.waypoint == null || screen.layoutRowReveal[i] <= 0) continue;
			selectRow(screen, entry.waypoint, i);
			return true;
		}
		return size > 0;
	}

	private static void selectRow(WaypointListScreen screen, Waypoint waypoint, int index) {
		screen.clearTextInputFocus();
		screen.clearMultiSelection();
		screen.selectWaypoint(waypoint);
		// Selecting another row can remove a formerly matching row that was kept visible for editing.
		if (index >= screen.listEntries.size() || screen.listEntries.get(index).waypoint != waypoint) {
			index = firstSearchMatch(screen.listEntries, Set.of(waypoint.getId()));
			if (index < 0) return;
		}
		screen.ensureLayoutCache();
		double rowTop = screen.layoutRowTops[index];
		double rowBottom = rowTop + screen.listRowHeight;
		double scrollDelta = rowTop < screen.listTop ? rowTop - screen.listTop
			: Math.max(0, rowBottom - screen.listTop - screen.listHeight);
		screen.listScroll = screen.clampListScroll(screen.listScroll + scrollDelta, (int)Math.ceil(screen.layoutContentHeight));
	}
}
