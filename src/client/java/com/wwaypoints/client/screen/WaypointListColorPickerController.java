package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.HsvPickerMath;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointColors;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

final class WaypointListColorPickerController {
	private WaypointListColorPickerController() {
	}

	static int quickColorSwatchRgb(WaypointListScreen screen, int index) {
		return WaypointColors.presetRgb(WaypointListDetailsStateController.folderEditorActive(screen), index);
	}

	static boolean handleColorSwatchClick(WaypointListScreen screen, double mouseX, double mouseY, boolean doubleClick) {
		if (screen.hsvSquareSize <= 0 || screen.colorEyedropperButton == null || !WidgetVisibility.get(screen.colorEyedropperButton) || screen.isCurrentEditLocked()) {
			return false;
		}
		int size = WaypointListColorPickerController.colorSwatchSize(screen);
		boolean wideEditor = WaypointListDetailsStateController.wideCollectionEditorActive(screen);
		int gap = WaypointListColorPickerRenderer.swatchGap(wideEditor, largeUiScale(screen));
		int y = screen.hsvSquareY;
		for (int i = 0; i < WaypointListScreen.QUICK_COLOR_SWATCH_COUNT; i++) {
			int x = screen.hsvSquareX + i * (size + gap);
			if (WaypointListRules.isMouseOverRect(mouseX, mouseY, x, y, size, size)) {
				if (doubleClick) {
					openColorPresetEditor(screen, i);
					return true;
				}
				chooseQuickColor(screen, i);
				return true;
			}
		}
		return false;
	}

	/** The player picked a swatch. Loading a color without a choice uses setCurrentHsv, which leaves a draft unedited. */
	static void chooseQuickColor(WaypointListScreen screen, int index) {
		float[] hsv = ColorUtil.rgbToHsv(quickColorSwatchRgb(screen, index));
		setCurrentHsv(screen, hsv[0], hsv[1], hsv[2], screen.selected != null || screen.isBulkEditActive());
		if (screen.selected == null && !screen.isBulkEditActive()) {
			screen.createDraftStyleTouched = true;
		}
		screen.updateActionButtons();
	}

	static void openColorPresetEditor(WaypointListScreen screen, int index) {
		screen.colorPresetEditMode = true;
		screen.colorPresetEditFolder = WaypointListDetailsStateController.folderEditorActive(screen);
		screen.colorPresetEditIndex = index;
		screen.colorPresetEditReturnHueDeg = screen.currentHueDeg;
		screen.colorPresetEditReturnSaturation = screen.currentSaturation;
		screen.colorPresetEditReturnValue = screen.currentValue;
		openExpandedColorPicker(screen);
		float[] hsv = ColorUtil.rgbToHsv(WaypointColors.presetRgb(screen.colorPresetEditFolder, screen.colorPresetEditIndex));
		setCurrentHsv(screen, hsv[0], hsv[1], hsv[2], false);
		if (screen.colorHexField != null) {
			WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
			screen.setFocused(screen.colorHexField);
			screen.colorHexField.setFocused(true);
			screen.colorHexField.setHighlightPos(0);
			screen.colorHexField.setCursorPosition(screen.colorHexField.getValue().length());
		}
	}

	static void openExpandedColorPicker(WaypointListScreen screen) {
		screen.colorPickerExpanded = true;
		screen.colorPickerClosing = false;
		screen.colorPickerAnimStartedAtMs = UiAnimations.all() ? System.currentTimeMillis() : 0L;
	}

	static void closeExpandedColorPicker(WaypointListScreen screen) {
		if (!screen.colorPickerExpanded) {
			return;
		}
		screen.hsvDragSv = false;
		screen.hsvDragHue = false;
		WaypointListColorPickerController.hideAndUnfocusColorHexField(screen);
		if (UiAnimations.all()) {
			screen.colorPickerClosing = true;
			screen.colorPickerAnimStartedAtMs = System.currentTimeMillis();
		} else {
			screen.colorPickerExpanded = false;
			screen.colorPickerClosing = false;
			screen.colorPickerAnimStartedAtMs = 0L;
		}
	}

	static float colorPickerVisualProgress(WaypointListScreen screen) {
		if (!screen.colorPickerExpanded) {
			return 0.0F;
		}
		if (!UiAnimations.all()) {
			return 1.0F;
		}
		float t = UiAnimations.progress(screen.colorPickerAnimStartedAtMs, 145L);
		float eased = UiAnimations.easeOutCubic(t);
		if (screen.colorPickerClosing) {
			eased = 1.0F - eased;
			if (t >= 1.0F) {
				screen.colorPickerExpanded = false;
				screen.colorPickerClosing = false;
				screen.colorPickerAnimStartedAtMs = 0L;
				WaypointListColorPickerController.hideAndUnfocusColorHexField(screen);
				return 0.0F;
			}
		}
		return Mth.clamp(eased, 0.0F, 1.0F);
	}

	static void closeColorPresetEditor(WaypointListScreen screen) {
		if (!screen.colorPresetEditMode) {
			return;
		}
		screen.colorPresetEditMode = false;
		screen.colorPresetEditIndex = -1;
		restoreCurrentColorFromEditTarget(screen);
		WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
	}

	static void updateColorPresetEditRgb(WaypointListScreen screen, int rgb) {
		if (!screen.colorPresetEditMode || screen.colorPresetEditIndex < 0) {
			return;
		}
		WaypointColors.setPresetRgb(screen.colorPresetEditFolder, screen.colorPresetEditIndex, rgb);
		float[] hsv = ColorUtil.rgbToHsv(rgb);
		setCurrentHsv(screen, hsv[0], hsv[1], hsv[2], false);
		WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
	}

	static void updateColorPresetEditHsv(WaypointListScreen screen, float hueDeg, float saturation, float value) {
		int rgb = ColorUtil.hsvToRgb(hueDeg, Mth.clamp(saturation, 0.0f, 1.0f), Mth.clamp(value, 0.0f, 1.0f)) & 0xFFFFFF;
		updateColorPresetEditRgb(screen, rgb);
	}

	static void updateColorPresetHsvFromSquare(WaypointListScreen screen, double mouseX, double mouseY) {
		int pickerY = WaypointListColorPickerController.expandedColorPickerY(screen);
		int size = WaypointListColorPickerController.expandedColorPickerSquareSize(screen);
		HsvPickerMath.SaturationValue point = HsvPickerMath.saturationValue(
			mouseX,
			mouseY,
			WaypointListColorPickerController.expandedColorPickerX(screen),
			pickerY,
			size
		);
		updateColorPresetEditHsv(screen, screen.currentHueDeg, point.saturation(), point.value());
	}

	static void updateColorPresetHueFromSlider(WaypointListScreen screen, double mouseY) {
		int pickerY = WaypointListColorPickerController.expandedColorPickerY(screen);
		updateColorPresetEditHsv(
			screen,
			HsvPickerMath.hueDegrees(mouseY, pickerY, WaypointListColorPickerController.expandedColorPickerSquareSize(screen)),
			screen.currentSaturation,
			screen.currentValue
		);
	}

	static boolean colorPresetEditCanReset(WaypointListScreen screen) {
		return screen.colorPresetEditMode
			&& screen.colorPresetEditIndex >= 0
			&& !WaypointColors.presetMatchesDefault(screen.colorPresetEditFolder, screen.colorPresetEditIndex);
	}

	static void resetColorPresetEditSlot(WaypointListScreen screen) {
		if (!screen.colorPresetEditMode || screen.colorPresetEditIndex < 0 || !colorPresetEditCanReset(screen)) {
			return;
		}
		int rgb = WaypointColors.defaultPresetRgb(screen.colorPresetEditFolder, screen.colorPresetEditIndex);
		updateColorPresetEditRgb(screen, rgb);
	}

	static void restoreCurrentColorFromEditTarget(WaypointListScreen screen) {
		Waypoint anchor = screen.currentEditAnchor();
		if (anchor != null) {
			setCurrentHsv(screen, anchor.getHueDeg(), anchor.getSaturation(), anchor.getValue(), false);
			return;
		}
		setCurrentHsv(screen, screen.colorPresetEditReturnHueDeg, screen.colorPresetEditReturnSaturation, screen.colorPresetEditReturnValue, false);
	}

	static void renderColorSwatches(WaypointListScreen screen, GuiGraphics guiGraphics) {
		if (guiGraphics == null || screen.hsvSquareSize <= 0 || screen.colorEyedropperButton == null || !WidgetVisibility.get(screen.colorEyedropperButton)) {
			return;
		}
		int size = WaypointListColorPickerController.colorSwatchSize(screen);
		boolean wideEditor = WaypointListDetailsStateController.wideCollectionEditorActive(screen);
		boolean largeLayout = largeUiScale(screen);
		int gap = WaypointListColorPickerRenderer.swatchGap(wideEditor, largeLayout);
		WaypointListColorPickerRenderer.renderSwatches(
			guiGraphics,
			screen.colorEyedropperButton,
			screen.hsvSquareX,
			screen.hsvSquareY,
			size,
			gap,
			WaypointListScreen.QUICK_COLOR_SWATCH_COUNT,
			screen.currentColorRgb,
			screen.isCurrentEditLocked(),
			index -> quickColorSwatchRgb(screen, index)
		);
	}

	static int colorSwatchSize(WaypointListScreen screen) {
		boolean wideEditor = WaypointListDetailsStateController.wideCollectionEditorActive(screen);
		return WaypointListColorPickerRenderer.swatchSizeForAvailable(
			wideEditor, colorSwatchAvailableWidth(screen, wideEditor), largeUiScale(screen));
	}

	private static int colorSwatchAvailableWidth(WaypointListScreen screen, boolean wideEditor) {
		return colorSwatchAvailableWidth(detailsLayoutMetrics(screen, wideEditor), wideEditor);
	}

	private static int colorSwatchAvailableWidth(DetailsLayoutMetrics metrics, boolean wideEditor) {
		int rowX = metrics.labelX + metrics.rowInset;
		int rowRight = metrics.labelX + metrics.labelHeaderWidth() - metrics.rowInset - 2;
		return Math.max(0, rowRight - rowX);
	}

	private static DetailsLayoutMetrics detailsLayoutMetrics(WaypointListScreen screen, boolean wideEditor) {
		return DetailsLayoutMetrics.from(
			screen.detailsScrollLeft,
			screen.detailsScrollWidth,
			screen.settingsRowGap,
			screen.labelIconValueButton != null ? screen.labelIconValueButton.getHeight() : 22,
			wideEditor,
			screen.commonBulkFieldsEditorActive(),
			WaypointListDetailsStateController.folderEditorActive(screen)
		);
	}

	static boolean largeUiScale(WaypointListScreen screen) {
		return screen != null && UiScale.usesLargeMenuLayout(screen.minecraftClient(), WaypointsClient.getConfig());
	}

	static void applyHexColorIfValid(WaypointListScreen screen, String raw) {
		if (screen.suppressColorHexFieldUpdate || raw == null) {
			return;
		}
		Integer parsed = HexColorText.parseFlexible(raw);
		if (parsed == null && raw != null && !raw.isBlank() && !HexColorText.looksLikeIncompleteHex(raw)) {
			parsed = 0x000000;
		}
		if (parsed == null) {
			return;
		}
		int rgb = parsed & 0xFFFFFF;
		if (screen.colorPresetEditMode) {
			WaypointListColorPickerController.updateColorPresetEditRgb(screen, rgb);
			return;
		}
		float[] hsv = ColorUtil.rgbToHsv(rgb);
		setCurrentHsv(screen, hsv[0], hsv[1], hsv[2], screen.selected != null || screen.isBulkEditActive());
		if (screen.selected == null && !screen.isBulkEditActive()) {
			screen.createDraftStyleTouched = true;
		}
		screen.updateActionButtons();
	}

	static void setCurrentHsv(WaypointListScreen screen, float hueDeg, float saturation, float value, boolean applyToSelected) {
		screen.currentHueDeg = hueDeg;
		screen.currentSaturation = Mth.clamp(saturation, 0.0f, 1.0f);
		screen.currentValue = Mth.clamp(value, 0.0f, 1.0f);
		screen.currentColorRgb = ColorUtil.hsvToRgb(screen.currentHueDeg, screen.currentSaturation, screen.currentValue) & 0xFFFFFF;
		if (applyToSelected && screen.currentEditAnchor() != null) {
			java.util.List<Waypoint> bulkSelection = screen.currentBulkEditSelection();
			EditCollection bulkCollection = screen.currentBulkEditCollection();
			if (bulkCollection != null) {
				if (screen.isCurrentEditLocked()) {
					screen.updateActionButtons();
					return;
				}
				screen.pushUndoStateForEditIfNeeded("color");
				for (Waypoint waypoint : bulkSelection) {
					if (waypoint == null) {
						continue;
					}
					waypoint.setColorHsv(screen.currentHueDeg, screen.currentSaturation, screen.currentValue);
					if (waypoint.getType() == Waypoint.Type.CLUMP) {
						WaypointsClient.waypointManager.syncClumpMembersAppearance(waypoint.getId(), waypoint.getColor(), waypoint.getIconId());
					}
				}
				screen.markDirty();
				screen.rebuildList();
				screen.updateActionButtons();
				return;
			}
			if (screen.isSelectedLockedIncludingContainers()) {
				screen.updateActionButtons();
				return;
			}
			screen.pushUndoStateForEditIfNeeded("color");
			screen.selected.setColorHsv(screen.currentHueDeg, screen.currentSaturation, screen.currentValue);
			if (screen.selected.getType() == Waypoint.Type.CLUMP) {
				WaypointsClient.waypointManager.syncClumpMembersAppearance(screen.selected.getId(), screen.selected.getColor(), screen.selected.getIconId());
			}
			screen.markDirty();
			screen.rebuildList();
			screen.updateActionButtons();
			return;
		}
	}

	static void renderExpandedColorPickerOverlay(WaypointListScreen screen, GuiGraphics guiGraphics) {
		if (!screen.colorPickerExpanded || screen.hsvSquareSize <= 0) {
			hideColorHexFieldFromWidgetPass(screen);
			return;
		}
		float pickerT = colorPickerVisualProgress(screen);
		if (pickerT <= 0.06F) {
			hideColorHexFieldFromWidgetPass(screen);
			return;
		}
		int size = expandedColorPickerSquareSize(screen);
		WaypointListColorPickerRenderer.renderExpandedOverlay(
			guiGraphics,
			screen.colorHexField,
			WaypointListScreen.RESET_ICON_TEX,
			expandedColorPickerX(screen),
			screen.hsvSquareY + WaypointListColorPickerController.colorSwatchSize(screen) + 8,
			size,
			14,
			20,
			screen.colorPresetEditMode,
			screen.colorPickerClosing,
			pickerT,
			screen.currentHueDeg,
			screen.currentSaturation,
			screen.currentValue,
			colorPresetEditCanReset(screen),
			isMouseOverColorPresetResetButton(screen, screen.lastScaledMouseX, screen.lastScaledMouseY)
		);
	}

	static void hideColorHexFieldFromWidgetPass(WaypointListScreen screen) {
		if (screen.colorHexField != null) {
			WidgetVisibility.set(screen.colorHexField, false);
			screen.colorHexField.active = false;
		}
	}

	static void hideAndUnfocusColorHexField(WaypointListScreen screen) {
		if (screen.colorHexField == null) {
			return;
		}
		WidgetVisibility.set(screen.colorHexField, false);
		screen.colorHexField.active = false;
		screen.colorHexField.setFocused(false);
		if (screen.getFocused() == screen.colorHexField) {
			screen.setFocused(null);
		}
	}

	static boolean handleColorPickerOverlayClick(WaypointListScreen screen, MouseButtonEvent event) {
		if (event == null) return false;
		if (screen.colorPickerClosing) return true;
		if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return isMouseOverColorPickerOverlay(screen, event.x(), event.y());
		}
		if (screen.colorEyedropperButton != null && WidgetVisibility.get(screen.colorEyedropperButton) && screen.colorEyedropperButton.isMouseOver(event.x(), event.y())) {
			WaypointListColorPickerController.closeExpandedColorPicker(screen);
			WaypointListColorPickerController.closeColorPresetEditor(screen);
			return true;
		}
		if (!WaypointListColorPickerController.isMouseOverColorPickerOverlay(screen, event.x(), event.y())) {
			WaypointListColorPickerController.closeExpandedColorPicker(screen);
			WaypointListColorPickerController.closeColorPresetEditor(screen);
			if (screen.colorHexField != null) {
				screen.colorHexField.setFocused(false);
			}
			return true;
		}
		if (screen.colorHexField != null && WaypointListRules.isMouseOverRect(event.x(), event.y(), screen.colorHexField.getX(), screen.colorHexField.getY(), screen.colorHexField.getWidth(), screen.colorHexField.getHeight())) {
			screen.setFocused(screen.colorHexField);
			screen.colorHexField.setFocused(true);
			com.wwaypoints.client.compat.InputCompat.mouseClicked(screen.colorHexField, event, false);
			return true;
		}
		if (WaypointListColorPickerController.isMouseOverHsvSquare(screen, event.x(), event.y())) {
			screen.hsvDragSv = true;
			if (screen.colorPresetEditMode) {
				WaypointListColorPickerController.updateColorPresetHsvFromSquare(screen, event.x(), event.y());
			} else {
				WaypointListColorPickerController.updateHsvFromSquare(screen, event.x(), event.y(), screen.selected != null || screen.isBulkEditActive());
			}
			WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
			return true;
		}
		if (WaypointListColorPickerController.isMouseOverHsvHue(screen, event.x(), event.y())) {
			screen.hsvDragHue = true;
			if (screen.colorPresetEditMode) {
				WaypointListColorPickerController.updateColorPresetHueFromSlider(screen, event.y());
			} else {
				WaypointListColorPickerController.updateHueFromSlider(screen, event.y(), screen.selected != null || screen.isBulkEditActive());
			}
			WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
			return true;
		}
		if (screen.colorPresetEditMode && WaypointListColorPickerController.isMouseOverColorPresetResetButton(screen, event.x(), event.y())) {
			WaypointListColorPickerController.resetColorPresetEditSlot(screen);
			return true;
		}
		return true;
	}

	static boolean isMouseOverColorPickerOverlay(WaypointListScreen screen, double mouseX, double mouseY) {
		int size = expandedColorPickerSquareSize(screen);
		return WaypointListColorPickerRenderer.isMouseOverOverlay(
			mouseX, mouseY, screen.colorPickerExpanded, expandedColorPickerX(screen), expandedColorPickerY(screen), size, screen.hsvHueWidth, screen.colorPresetEditMode
		);
	}

	static boolean isMouseOverColorPresetResetButton(WaypointListScreen screen, double mouseX, double mouseY) {
		int size = expandedColorPickerSquareSize(screen);
		return WaypointListColorPickerRenderer.isMouseOverReset(mouseX, mouseY, screen.colorPresetEditMode, expandedColorPickerX(screen), expandedColorPickerY(screen), size);
	}

	static void syncHexFieldToCurrentColor(WaypointListScreen screen) {
		if (screen.colorHexField != null) {
			screen.suppressColorHexFieldUpdate = true;
			screen.colorHexField.setValue(HexColorText.format(screen.currentColorRgb));
			screen.suppressColorHexFieldUpdate = false;
		}
	}

	static boolean isMouseOverHsvSquare(WaypointListScreen screen, double mouseX, double mouseY) {
		int y = expandedColorPickerY(screen);
		int size = expandedColorPickerSquareSize(screen);
		int x = expandedColorPickerX(screen);
		return WaypointListColorPickerRenderer.isMouseOverSquare(mouseX, mouseY, screen.colorPickerExpanded, x, y, size);
	}

	static boolean isMouseOverHsvHue(WaypointListScreen screen, double mouseX, double mouseY) {
		int y = expandedColorPickerY(screen);
		int size = expandedColorPickerSquareSize(screen);
		return WaypointListColorPickerRenderer.isMouseOverHue(mouseX, mouseY, screen.colorPickerExpanded, expandedColorPickerX(screen), y, size, screen.hsvHueWidth);
	}

	static void updateHsvFromSquare(WaypointListScreen screen, double mouseX, double mouseY, boolean applyToSelected) {
		if (!applyToSelected && screen.selected == null) screen.createDraftStyleTouched = true;
		int pickerY = expandedColorPickerY(screen);
		int size = expandedColorPickerSquareSize(screen);
		HsvPickerMath.SaturationValue point = HsvPickerMath.saturationValue(
			mouseX,
			mouseY,
			expandedColorPickerX(screen),
			pickerY,
			size
		);
		setCurrentHsv(screen, screen.currentHueDeg, point.saturation(), point.value(), applyToSelected);
	}

	static void updateHueFromSlider(WaypointListScreen screen, double mouseY, boolean applyToSelected) {
		if (!applyToSelected && screen.selected == null) screen.createDraftStyleTouched = true;
		int pickerY = expandedColorPickerY(screen);
		setCurrentHsv(
			screen,
			HsvPickerMath.hueDegrees(mouseY, pickerY, expandedColorPickerSquareSize(screen)),
			screen.currentSaturation,
			screen.currentValue,
			applyToSelected
		);
	}

	static int expandedColorPickerY(WaypointListScreen screen) {
		return WaypointListColorPickerRenderer.expandedY(screen.hsvSquareY, WaypointListColorPickerController.colorSwatchSize(screen));
	}

	static int expandedColorPickerX(WaypointListScreen screen) {
		int size = expandedColorPickerSquareSize(screen);
		return WaypointListColorPickerRenderer.expandedX(screen.hsvSquareX, size, screen.hsvHueWidth, screen.colorPresetEditMode, screen.colorEyedropperButton);
	}

	static int expandedColorPickerSquareSize(WaypointListScreen screen) {
		return WaypointListColorPickerRenderer.expandedSquareSize(screen.hsvSquareSize);
	}
}







