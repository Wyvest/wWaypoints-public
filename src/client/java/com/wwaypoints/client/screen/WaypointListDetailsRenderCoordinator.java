package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;
import net.minecraft.client.gui.GuiGraphics;

final class WaypointListDetailsRenderCoordinator {
	private WaypointListDetailsRenderCoordinator() {
	}

	static void renderDetailsRowDividers(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointListDetailsRowDividers.render(
			guiGraphics,
			screen.detailsScrollWidth,
			screen.detailsScrollState.widgets(),
			screen.lockedToggleRow,
			screen.openClumpToggleButton,
			screen.groupCollapseDistanceSlider
		);
	}

	static void renderCustomizeLayout(WaypointListScreen screen, GuiGraphics guiGraphics) {
		if (guiGraphics == null) {
			return;
		}
		EditCollection bulkCollection = screen.currentBulkEditCollection();
		if (screen.multiSelectedIds.size() > 1 && bulkCollection == null) {
			return;
		}
		renderEditCardChrome(screen, guiGraphics);
		renderTopFieldLabels(screen, guiGraphics);
	}

	static void renderEditCardChrome(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointDetailsPanelRenderer.renderEditCardChrome(
			guiGraphics,
			screen.waypointListFont(),
			screen.nameField,
			screen.detailsLeft,
			screen.detailsTop,
			screen.detailsWidth,
			screen.detailsScrollLeft,
			screen.detailsScrollTop,
			screen.detailsScrollBottom,
			screen.detailsScrollWidth,
			screen.propertiesPanelTop,
			WaypointListDetailsStateController.advancedPanelTop(screen),
			WaypointListDetailsStateController.folderNamePanelBottom(screen),
			WaypointListDetailsStateController.folderEditorActive(screen),
			screen.commonBulkFieldsEditorActive(),
			WaypointListDetailsStateController.wideCollectionEditorActive(screen),
			screen.lockedToggleRow,
			screen.groupCollapseDistanceSlider
		);
	}

	static void renderTopFieldLabels(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointDetailsPanelRenderer.renderTopFieldLabels(guiGraphics, screen.waypointListFont(), screen.nameField, screen.xField, screen.yField, screen.zField);
	}

	static void renderFolderToggleIcon(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointDetailsPanelRenderer.renderFolderToggleIcon(
			guiGraphics,
			screen.waypointListFont(),
			screen.folderToggleButton,
			screen.isRootScope(),
			screen.isFolderScopeWithGroups(),
			screen.isFolderToggleOpen(),
			screen.folderToggleIconTexture()
		);
	}

	static void renderHoverOutlines(WaypointListScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
		WaypointListHoverOutlineRenderer.render(
			guiGraphics,
			screen.children(),
			mouseX,
			mouseY,
			screen.screenScale,
			screen.draggingActive,
			screen.draggingActive && screen.isBackDropTarget(mouseX, mouseY),
			screen.draggingActive && screen.isDragEligibleForDimensionDrop() && screen.isDragOverDimensionButton(mouseX, mouseY),
			screen.backButton,
			screen.dimensionButton,
			screen.labelTypeDropdown,
			screen.outlineThicknessSlider,
			screen.iconScaleSlider,
			screen.groupCollapseDistanceSlider
		);
	}

	static void renderDetailsScrollWidgets(WaypointListScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		WaypointDetailsScrollRenderer.render(
			guiGraphics,
			screen.detailsScrollState,
			screen.detailsScrollLeft,
			screen.detailsScrollWidth,
			screen.detailsScrollTop,
			screen.detailsScrollBottom,
			mouseX,
			mouseY,
			delta,
			screen.screenScale,
			() -> {
				renderDetailsRowDividers(screen, guiGraphics);
				renderIconPreviewBox(screen, guiGraphics);
				renderAdvancedCollapseDistanceRow(screen, guiGraphics, mouseX, mouseY);
			}
		);
	}

	static void renderIconPreviewBox(WaypointListScreen screen, GuiGraphics guiGraphics) {
		IconElement.Source source = WaypointListIconDropdownState.currentQuickIconSource(screen);
		boolean multipleIconTypes = WaypointListIconDropdownState.bulkHasMultipleIconTypes(screen);
		Waypoint bulkPreviewWaypoint = null;
		IconElement bulkPreviewIcon = null;
		String bulkPreviewWorldBlockIconId = null;
		String bulkPreviewRememberedBlockIconId = null;
		Waypoint displayedStyleTarget = null;
		String nameFieldValue = null;
		if (multipleIconTypes) {
			bulkPreviewWaypoint = WaypointListIconDropdownState.currentBulkIconPreviewWaypoint(screen);
			if (bulkPreviewWaypoint != null) {
				bulkPreviewIcon = WaypointListStyleEditingController.effectiveIconElement(bulkPreviewWaypoint);
				bulkPreviewWorldBlockIconId = WaypointListIconDropdownState.currentWorldBlockIconId(screen, bulkPreviewWaypoint);
				bulkPreviewRememberedBlockIconId = WaypointListRules.rememberedBlockIconId(bulkPreviewWaypoint);
			}
		} else if (source == IconElement.Source.FIRST_LETTER) {
			bulkPreviewWaypoint = WaypointListIconDropdownState.currentBulkIconPreviewWaypoint(screen);
			displayedStyleTarget = WaypointListStyleEditingController.singleDisplayedStyleTarget(screen);
			nameFieldValue = screen.nameField != null ? screen.nameField.getValue() : null;
		}
		WaypointDetailsIconPreviewPresenter.render(
			guiGraphics,
			screen.waypointListFont(),
			screen.detailsScrollLeft,
			screen.initialIconPreviewAnchor,
			screen.blockIconDropdown,
			screen.customIconDropdown,
			source,
			multipleIconTypes,
			source == IconElement.Source.BLOCK ? WaypointListIconDropdownState.currentBlockIconId(screen) : null,
			source == IconElement.Source.CUSTOM ? WaypointListIconDropdownState.currentCustomIconPreviewFile(screen) : null,
			nameFieldValue,
			bulkPreviewWaypoint,
			displayedStyleTarget,
			bulkPreviewIcon,
			bulkPreviewWorldBlockIconId,
			bulkPreviewRememberedBlockIconId,
			WaypointListScreen.DEFAULT_BLOCK_ICON_ID
		);
	}

	static void renderAdvancedCollapseDistanceRow(WaypointListScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
		WaypointDetailsPanelRenderer.renderAdvancedCollapseDistanceRow(
			guiGraphics,
			screen.waypointListFont(),
			screen.groupCollapseDistanceSlider,
			screen.detailsScrollLeft,
			screen.detailsScrollWidth,
			mouseX,
			mouseY,
			WaypointListScreen.COLLAPSE_ICON_TEX
		);
	}

	static void renderEyedropperButtonIcon(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointDetailsPanelRenderer.renderEyedropperButtonIcon(guiGraphics, screen.colorEyedropperButton, WaypointListScreen.EYEDROPPER_ICON_TEX);
	}

	static void renderOpenLabelEditorIcon(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointDetailsPanelRenderer.renderOpenLabelEditorIcon(guiGraphics, screen.waypointListFont(), screen.labelCustomizeButton, WaypointListScreen.OPEN_MENU_ICON_TEX);
	}

	static void renderCreateCoordHints(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointListCoordinateFields.renderCreateHints(
			guiGraphics,
			screen.waypointListFont(),
			screen.selected != null,
			screen.createHintsActive,
			screen.xField,
			screen.yField,
			screen.zField,
			screen.createHintX,
			screen.createHintY,
			screen.createHintZ,
			WaypointListScreen.HINT_TEXT_RGB
		);
	}

	static void renderStatusToast(WaypointListScreen screen, GuiGraphics guiGraphics) {
		if (WaypointListStatusToastRenderer.render(
			guiGraphics,
			screen.waypointListFont(),
			screen.statusToastText,
			screen.statusToastUntilMs,
			screen.windowLeft,
			screen.windowTop,
			screen.windowWidth,
			screen.windowHeight,
			screen.clearUnlockedButton
		)) {
			screen.statusToastText = null;
		}
	}

	static void renderDetailsScrollbar(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointListDetailsScrollbarRenderer.render(
			guiGraphics,
			screen.detailsScrollState,
			screen.detailsScrollLeft,
			screen.detailsScrollWidth,
			screen.detailsScrollTop,
			screen.detailsScrollBottom,
			screen.detailsScrollContentHeight,
			screen.detailsScroll
		);
	}

	static void renderModeHint(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointListModeHeaderRenderer.State state = WaypointListModeHeaderRenderer.state(screen.multiSelectedIds.size(), screen.currentBulkEditCollection(), screen.selected);
		if (state.visible()) {
			WaypointListModeHeaderRenderer.render(
				guiGraphics,
				screen.waypointListFont(),
				screen.detailsLeft,
				screen.detailsWidth,
				screen.modeHintY,
				screen.modeHintHeight,
				state.createMode(),
				state.title(),
				state.helperText()
			);
		}
	}

	static void renderNamePlaceholder(WaypointListScreen screen, GuiGraphics guiGraphics) {
		WaypointListNamePlaceholderRenderer.render(guiGraphics, screen.waypointListFont(), screen.nameField, WaypointListDetailsStateController.bulkNameFieldHasMixedNames(screen), WaypointListScreen.HINT_TEXT_RGB);
	}

	static void renderHsvPicker(WaypointListScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
		WaypointListHsvPickerRenderer.render(screen, guiGraphics, mouseX, mouseY);
	}
}







