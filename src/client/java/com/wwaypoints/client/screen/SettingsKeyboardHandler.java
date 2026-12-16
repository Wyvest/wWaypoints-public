package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.compat.InputCompat;
import com.wwaypoints.client.label.compose.LabelComposition;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Function;

final class SettingsKeyboardHandler {
	private SettingsKeyboardHandler() {
	}

	static boolean keyPressed(SettingsScreen screen, KeyEvent event, Function<KeyEvent, Boolean> fallback) {
		var library = SettingsPageRouter.showingEmbeddedPresetLibrary(screen) ? screen.embeddedPresetLibrary : null;
		if (library != null && screen.getFocused() != null && event != null && event.key() == GLFW.GLFW_KEY_TAB) {
			boolean forward = !com.wwaypoints.client.compat.InputCompat.isShiftDown(event);
			if (screen.nextFocusPath(new net.minecraft.client.gui.navigation.FocusNavigationEvent.TabNavigation(forward)) == null) {
				screen.setFocused(null);
			}
		}
		if (library != null
			&& (screen.getFocused() == null || library.hasOpenModal() || library.editingPresetKeyMapping != null)
			&& library.keyPressed(event)) {
			return true;
		}
		if (SettingsTemplatesPage.handleImportModalKey(screen, event)) {
			return true;
		}
		if (handleComposerPresetRenameKey(screen, event)) {
			return true;
		}
		if (SettingsTemplatesPage.handleInlineRenameKey(screen, event)) {
			return true;
		}
		if (SettingsKeybindCaptureController.active(screen)) {
			return SettingsKeybindCaptureController.handleKey(screen, event);
		}
		if (handleGlobalEscapeKey(screen, event)) {
			return true;
		}
		if (UiInlineNumberInput.handleFocusedKey(screen, event)) return true;
		if (handleStylistEditBoxEnterKey(screen, event)) {
			return true;
		}
		if (handleSearchEnterKey(screen, event)) {
			return true;
		}
		if (SettingsComposerKeyboardHandler.handleComposerShortcutKey(screen, event)) {
			return true;
		}
		if (handleConfigUndoRedoKey(screen, event)) {
			return true;
		}
		if (screen.sharingAccount.invitePolicy.handleEnter(screen, event)) return true;
		return fallback.apply(event);
	}

	private static boolean handleComposerPresetRenameKey(SettingsScreen screen, KeyEvent event) {
		if (!screen.composerPresetRenameActive || event == null) {
			return false;
		}
		if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
			screen.composerExitPresetRename(true);
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
			screen.composerExitPresetRename(false);
			return true;
		}
		return false;
	}

	private static boolean handleGlobalEscapeKey(SettingsScreen screen, KeyEvent event) {
		if (event == null || event.key() != GLFW.GLFW_KEY_ESCAPE) {
			return false;
		}
		if (UiDropdown.isAnyMenuOpen()) {
			UiDropdown.closeAnyMenu();
			return true;
		}
		if (screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && screen.composerPreviewColorPickerOpen) {
			screen.composerClosePreviewColorPicker();
			return true;
		}
		if (cancelFocusedInlineEdit(screen.getFocused(), event)) return true;
		if (screen.isSearchActive()) {
			SettingsSearchCoordinator.onQueryChanged(screen, "");
			return true;
		}
		return false;
	}

	/**
	 * Screen.keyPressed closes the screen on Escape before the focused widget sees the key, so a
	 * slider's in-place number edit gets Escape first and cancels only the edit.
	 */
	static boolean cancelFocusedInlineEdit(GuiEventListener focused, KeyEvent event) {
		return focused instanceof NativeInlineEdit edit && edit.nativeInlineEditing() && InputCompat.keyPressed(focused, event);
	}

	private static boolean handleStylistEditBoxEnterKey(SettingsScreen screen, KeyEvent event) {
		if (!screen.isSearchActive()
			&& screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
			&& event != null
			&& (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)
			&& screen.getFocused() instanceof EditBox box) {
			box.setFocused(false);
			screen.setFocused(null);
			return true;
		}
		return false;
	}

	private static boolean handleSearchEnterKey(SettingsScreen screen, KeyEvent event) {
		List<SettingsSearchResult> cachedResults = screen.searchState.cachedResults();
		if (screen.isSearchActive() && screen.settingsSearchBox != null && screen.settingsSearchBox.isFocused()
			&& event != null && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)
			&& !cachedResults.isEmpty()) {
			SettingsSearchCoordinator.openResult(screen, cachedResults.get(0).entry());
			return true;
		}
		return false;
	}

	private static boolean handleConfigUndoRedoKey(SettingsScreen screen, KeyEvent event) {
		if (screen == null || event == null || screen.isSearchActive() || screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
			return false;
		}
		if (!UiInputUtil.isCtrlDown()) {
			return false;
		}
		if (event.key() == GLFW.GLFW_KEY_Z) {
			return UiInputUtil.isShiftDown() ? SettingsConfigUndoModel.redo(screen) : SettingsConfigUndoModel.undo(screen);
		}
		if (event.key() == GLFW.GLFW_KEY_Y) {
			return SettingsConfigUndoModel.redo(screen);
		}
		return false;
	}

	static boolean moveSelectedComposerElements(SettingsScreen screen, ModConfig cfg, LabelComposition comp, float dx, float dy) {
		return SettingsComposerTransformModel.moveSelectedElements(screen, cfg, comp, dx, dy);
	}
}







