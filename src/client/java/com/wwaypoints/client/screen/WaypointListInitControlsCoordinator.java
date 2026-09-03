package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.WaypointIcons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class WaypointListInitControlsCoordinator {
	private WaypointListInitControlsCoordinator() {
	}

	static void initScreen(WaypointListScreen screen) {
		boolean prevInitialized = screen.nameField != null;
		Minecraft mc = Minecraft.getInstance();
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		boolean sameWindowDimensions = shouldAnimateReinit(
			prevInitialized,
			screen.lastActualGuiWidth,
			screen.lastActualGuiHeight,
			actualW,
			actualH
		);
		if (prevInitialized && !sameWindowDimensions) {
			WaypointListScaleAnimation.reset(screen);
		}
		float previousScreenScale = screen.screenScale;
		UiSurfaceScaleTransition.FrameSnapshot previousFrame = sameWindowDimensions
			? WaypointListScaleAnimation.currentFrame(screen)
			: UiSurfaceScaleTransition.FrameSnapshot.empty();
		String prevSelectedId = screen.selected != null ? screen.selected.getId() : null;
		String prevName = prevInitialized && screen.nameField != null ? screen.nameField.getValue() : null;
		String prevX = prevInitialized && screen.xField != null ? screen.xField.getValue() : null;
		String prevY = prevInitialized && screen.yField != null ? screen.yField.getValue() : null;
		String prevZ = prevInitialized && screen.zField != null ? screen.zField.getValue() : null;
		float prevHue = screen.currentHueDeg;
		float prevSat = screen.currentSaturation;
		float prevVal = screen.currentValue;

		screen.clearWaypointWidgets();
		UiDropdown.closeAnyMenu();

		if (!prevInitialized) {
			screen.loadUndoHistoryForCurrentContextIfNeeded();
		}

		screen.screenScale = WaypointListScreen.computeMenuScreenScale(mc, WaypointsClient.getConfig(), actualW, actualH);
		screen.width = Math.max(1, Math.round(actualW / screen.screenScale));
		screen.height = Math.max(1, Math.round(actualH / screen.screenScale));
		screen.lastActualGuiWidth = actualW;
		screen.lastActualGuiHeight = actualH;
		screen.uiScale = 1.0f;
		WaypointListInitLayout.Frame frameLayout = screen.mapEditorOnly
			? WaypointListInitLayout.mapEditorFrame(screen.width, screen.height, screen.uiScale, largeWaypointMenuScale())
			: WaypointListInitLayout.frame(screen.width, screen.height, screen.uiScale, largeWaypointMenuScale());
		screen.listRowHeight = frameLayout.listRowHeight();
		screen.listRowGap = frameLayout.listRowGap();
		screen.listSpacing = frameLayout.listSpacing();
		screen.listInnerPadding = frameLayout.listInnerPadding();
		screen.listScrollPadding = frameLayout.listScrollPadding();
		screen.contextRowHeight = frameLayout.contextRowHeight();
		screen.contextPad = frameLayout.contextPad();
		screen.contextHpad = frameLayout.contextHpad();
		screen.windowWidth = frameLayout.windowWidth();
		screen.windowHeight = frameLayout.windowHeight();
		screen.windowLeft = frameLayout.windowLeft();
		screen.windowTop = frameLayout.windowTop();
		boolean compact = frameLayout.compact();
		int panelPadding = frameLayout.panelPadding();
		int headerHeight = frameLayout.headerHeight();
		int headerGap = frameLayout.headerGap();
		screen.listLeft = frameLayout.listLeft();
		screen.listWidth = frameLayout.listWidth();
		screen.detailsLeft = frameLayout.detailsLeft();
		screen.detailsWidth = frameLayout.detailsWidth();
		screen.detailsTop = frameLayout.detailsTop();

		initListHeaderControls(screen, compact, frameLayout.largeCompact(), screen.detailsTop + headerHeight + headerGap + screen.screenFont().lineHeight + 4);
		refreshNavigationStateAfterHeaderInit(screen);
		if (screen.mapEditorOnly && !(screen instanceof WaypointMapListPanel)) {
			screen.backButton.visible = false;
			screen.folderToggleButton.visible = false;
			screen.addWaypointButton.visible = false;
			screen.searchBox.visible = false;
			screen.dimensionButton.visible = false;
		} else if (screen instanceof WaypointMapListPanel) {
			screen.addWaypointButton.visible = false;
			screen.dimensionButton.visible = false;
		}

		WaypointListInitLayout.Content contentLayout = WaypointListInitLayout.content(frameLayout, screen.uiScale, screen.searchBox.getY(), screen.screenFont().lineHeight);
		screen.sectionTitleY = contentLayout.sectionTitleY();
		screen.modeHintHeight = contentLayout.modeHintHeight();
		screen.modeHintY = contentLayout.modeHintY();
		int rowGap = contentLayout.rowGap();
		screen.listTop = contentLayout.listTop();
		int baseBtnH = contentLayout.baseButtonHeight();
		screen.listHeight = contentLayout.listHeight();
		int fieldHeight = contentLayout.fieldHeight();
		WaypointListInitLayout.TopFields topFields = WaypointListInitLayout.topFields(frameLayout, contentLayout, screen.waypointListFont().width("Copy Coords"));
		int y = initPrimaryEditFields(screen, topFields, fieldHeight, baseBtnH, rowGap);

		int btnH = baseBtnH;
		int pickerGap = 6;
		screen.hsvHueWidth = 14;
		int opacityW = 14;
		int opacityGap = 4;
		int extrasW = pickerGap + screen.hsvHueWidth + pickerGap + (opacityW * 2) + opacityGap;
		int preferredPicker = contentLayout.preferredPicker();
		int labelCardW = frameLayout.largeCompact()
			? Math.max(120, (screen.detailsWidth - 10) / 2)
			: Math.max(240, (screen.detailsWidth - 10) / 2);
		int blockCardW = frameLayout.largeCompact()
			? Math.max(120, screen.detailsWidth - labelCardW - 10)
			: Math.max(220, screen.detailsWidth - labelCardW - 10);
		int labelCardX = screen.detailsLeft;
		int blockCardX = screen.detailsLeft + labelCardW + 10;
		int cardTop = y;
		int cardPad = contentLayout.cardPad();

		int createY = contentLayout.createY();
		int deleteY = contentLayout.deleteY();
		screen.footerActionY = contentLayout.closeY();
		int detailsScrollBottom = WaypointListInitLayout.detailsScrollBottom(frameLayout, contentLayout);
		initEditCardGeometry(screen, compact, rowGap, detailsScrollBottom, preferredPicker, labelCardW, blockCardW, labelCardX, blockCardX, cardTop, cardPad, extrasW, pickerGap);
		initHiddenColorEditControls(screen, btnH);

		screen.createButton = new UiButton(screen.detailsLeft, createY, Math.max(0, screen.detailsWidth), btnH, Component.literal("Create"), screen::primaryAction, true, UiButton.Style.PRIMARY);
		screen.addWaypointWidget(screen.createButton);

		initPropertyControls(screen, btnH);
		initLabelPresetControls(screen, btnH);
		initLabelIconControls(screen, btnH);
		initLabelBehaviorControls(screen, btnH);
		initBlockAndFullWidthControls(screen, btnH);
		screen.finishInitLayoutAndRestoreSelection(panelPadding, btnH, contentLayout.closeY(), prevInitialized, prevSelectedId, prevName, prevX, prevY, prevZ, prevHue, prevSat, prevVal);
		boolean scaleChanged = sameWindowDimensions && Math.abs(previousScreenScale - screen.screenScale) > 0.0001F;
		WaypointListScaleAnimation.startFromFrame(screen, previousFrame, scaleChanged);
	}

	static boolean shouldAnimateReinit(boolean prevInitialized, int previousActualW, int previousActualH, int actualW, int actualH) {
		return prevInitialized && previousActualW == actualW && previousActualH == actualH;
	}

	private static boolean largeWaypointMenuScale() {
		return UiScale.usesLargeMenuLayout(Minecraft.getInstance(), WaypointsClient.getConfig());
	}

	static void initPropertyControls(WaypointListScreen screen, int buttonHeight) {
		int width = Math.max(0, screen.propertiesPanelWidth);
		screen.propertiesHeaderWidget = new SectionHeaderWidget(screen.propertiesPanelLeft, screen.propertiesPanelTop, width, 20, "Properties");
		screen.addWaypointWidget(screen.propertiesHeaderWidget);
		screen.groupCollapseDistanceSlider = new WaypointRangedFloatSlider(
			screen.propertiesPanelLeft,
			screen.propertiesPanelTop,
			width,
			buttonHeight,
			() -> WaypointListSpecialPropertyActions.getSelectedGroupCollapseDistance(screen),
			value -> WaypointListSpecialPropertyActions.setSelectedGroupCollapseDistance(screen, value),
			8.0f,
			128.0f,
			1.0f,
			value -> WaypointListSpecialPropertyActions.groupCollapseDistanceLabel(screen, value),
			WaypointsClient.getConfig().groupCollapseDistance
		);
		screen.groupCollapseDistanceSlider.setEmbeddedRow(true);
		screen.addWaypointWidget(screen.groupCollapseDistanceSlider);
		screen.openClumpToggleButton = new ToggleRowWidget(
			screen.propertiesPanelLeft,
			screen.propertiesPanelTop,
			width,
			buttonHeight,
			"Clump Edits",
			() -> WaypointListSpecialPropertyActions.isCurrentClumpOpen(screen),
			() -> WaypointListSpecialPropertyActions.toggleOpenClump(screen),
			(guiGraphics, x, y, size, active) -> WaypointDetailsPanelRenderer.renderClumpToggleIcon(guiGraphics, WaypointListScreen.LABEL_STYLIST_ICON_TEX, x, y, size, active)
		);
		screen.addWaypointWidget(screen.openClumpToggleButton);
		screen.deleteOnArrivalToggleButton = new UiButton(
			screen.propertiesPanelLeft,
			screen.propertiesPanelTop,
			width,
			buttonHeight,
			WaypointListSpecialPropertyActions.deleteOnArrivalLabel(screen),
			() -> WaypointListSpecialPropertyActions.toggleDeleteOnArrival(screen),
			true
		);
		screen.addWaypointWidget(screen.deleteOnArrivalToggleButton);
	}

	static void initListHeaderControls(WaypointListScreen screen, boolean compact, boolean largeCompact, int searchY) {
		WaypointListHeaderLayout.Initial layout = WaypointListHeaderLayout.initial(compact, largeCompact, screen.uiScale, screen.listWidth);
		int dimBtnH = layout.buttonHeight();
		int dimGap = layout.gap();
		int dimW = layout.dimensionWidth();
		screen.headerBaseDimensionWidth = dimW;
		screen.navState = WaypointsClient.getWaypointMenuNavigationForCurrentContext();
		int backW = layout.backWidth();
		int backGap = layout.backGap();
		int folderToggleW = layout.folderToggleWidth();
		int folderToggleGap = layout.folderToggleGap();
		int addWaypointW = layout.addWaypointWidth();
		int addWaypointGap = layout.addWaypointGap();
		int searchW = layout.searchWidth();

		screen.backButton = new UiButton(screen.listLeft, searchY, backW, dimBtnH, Component.literal("←"), screen::goBackNavigation, true);
		screen.backButton.active = screen.navState != null && screen.navState.canGoBack();
		screen.addWaypointWidget(screen.backButton);

		screen.folderToggleButton = new UiButton(screen.listLeft + backW + backGap, searchY, folderToggleW, dimBtnH, Component.empty(), screen::toggleAllFoldersFolded, true);
		screen.addWaypointWidget(screen.folderToggleButton);
		screen.updateFolderToggleButtonState();

		int addWaypointX = screen.listLeft + backW + backGap + folderToggleW + folderToggleGap;
		screen.addWaypointButton = new UiButton(addWaypointX, searchY, addWaypointW, dimBtnH, Component.literal("+"), screen::openCreateMenu, true);
		screen.addWaypointWidget(screen.addWaypointButton);

		int searchX = addWaypointX + addWaypointW + addWaypointGap;
		screen.searchBox = SearchEditBoxFactory.create(screen.waypointListFont(), searchX, searchY, searchW, dimBtnH, Component.literal("Search"));
		screen.searchBox.setHint(Component.literal(largeCompact ? "Search" : "Search..."));
		screen.searchBox.setResponder(query -> {
			screen.applySearchFilter();
			screen.rebuildList();
			screen.updateFolderToggleButtonState();
		});
		screen.addWaypointWidget(screen.searchBox);

		screen.menuDimension = DimensionOption.fromDimensionId(WaypointsClient.getActiveDimensionId());
		screen.dimensionButton = new UiDropdown<>(
			searchX + searchW + dimGap,
			searchY,
			dimW,
			dimBtnH,
			DimensionOption.valuesList(),
			screen.menuDimension,
			v -> v != null ? v.label : "",
			v -> v != null ? v.icon : null,
			value -> {
				screen.menuDimension = value != null ? value : DimensionOption.OVERWORLD;
				WaypointsClient.setWaypointMenuDimensionOverride(screen.menuDimension.dimensionId);
				screen.contextMenuOpen = false;
				screen.draggingActive = false;
				screen.draggingEntry = null;
				screen.marqueeActive = false;
				screen.marqueeDragging = false;
				screen.loadFoldedGroupsForCurrentContext();
				screen.loadFoldedFoldersForCurrentContext();
				screen.navState = WaypointsClient.getWaypointMenuNavigationForCurrentContext();
				if (screen.backButton != null) {
					screen.backButton.active = screen.navState != null && screen.navState.canGoBack();
				}
				screen.updateFolderToggleButtonState();
				screen.listScroll = 0.0;
				screen.detailsScroll = 0.0;
				screen.clearMultiSelection();
				screen.selected = null;
				screen.selectedSnapshot = null;
				screen.dirty = false;
				screen.enterCreateMode(true);
				screen.applySearchFilter();
				screen.rebuildList();
				screen.updateActionButtons();
			}
		);
		screen.addWaypointWidget(screen.dimensionButton);
		screen.invitationButton = new SharingInvitationButton(
			screen.listLeft + screen.listWidth - dimBtnH,
			searchY,
			dimBtnH,
			() -> screen.renderedIncomingInvitationCount,
			screen::openInvitationInbox
		);
		screen.renderedInvitationCount = screen.currentInvitationCount();
		screen.renderedIncomingInvitationCount = screen.currentIncomingInvitationCount();
		screen.invitationButton.visible = !screen.mapEditorOnly && screen.renderedInvitationCount > 0;
		screen.addWaypointWidget(screen.invitationButton);
		screen.updateBackButtonState();
		screen.updateFolderToggleButtonState();
	}

	static void refreshNavigationStateAfterHeaderInit(WaypointListScreen screen) {
		screen.loadFoldedGroupsForCurrentContext();
		screen.loadFoldedFoldersForCurrentContext();
		screen.navState = WaypointsClient.getWaypointMenuNavigationForCurrentContext();
		if (screen.backButton != null) {
			screen.backButton.active = screen.navState != null && screen.navState.canGoBack();
		}
		screen.updateFolderToggleButtonState();
	}

	static void initFooterActionButtons(WaypointListScreen screen, int panelPadding, int btnH, int footerActionY) {
		UiButton cancelButton = new UiButton(
			screen.windowLeft + screen.windowWidth - panelPadding - 166,
			footerActionY,
			80,
			20,
			Component.literal("Delete"),
			screen::deleteSelected,
			true,
			UiButton.Style.DANGER
		).withLeadingIcon(PresetLibraryScreen.DELETE_ICON);
		screen.addWaypointWidget(cancelButton);
		screen.deleteButton = cancelButton;

		UiButton shareButton = new UiButton(
			screen.windowLeft + screen.windowWidth - panelPadding - 252,
			footerActionY,
			80,
			20,
			Component.literal("Share"),
			screen::openSharing,
			true,
			UiButton.Style.PRIMARY
		).withLeadingIcon(SharingInvitationButton.OUTGOING_ICON);
		screen.addWaypointWidget(shareButton);
		screen.shareButton = shareButton;

		UiButton stopSharingButton = new UiButton(
			screen.windowLeft + screen.windowWidth - panelPadding - 252,
			footerActionY,
			80,
			20,
			Component.literal("Stop Sharing"),
			screen::stopSharingSelectedFolder,
			true,
			UiButton.Style.DANGER
		);
		stopSharingButton.visible = false;
		screen.addWaypointWidget(stopSharingButton);
		screen.stopSharingButton = stopSharingButton;

		UiButton closeButton = new UiButton(
			screen.windowLeft + screen.windowWidth - panelPadding - 80,
			footerActionY,
			80,
			20,
			Component.literal("Cancel"),
			screen::closeScreen,
			true
		);
		screen.addWaypointWidget(closeButton);
		screen.closeButton = closeButton;

		int listControlsY = screen.listTop + screen.listHeight + 8;
		screen.clearUnlockedButton = new HoldToConfirmTextureButton(
			screen.listLeft,
			listControlsY,
			screen.listWidth,
			btnH,
			Component.literal("Clear Unlocked"),
			PresetLibraryScreen.DELETE_ICON,
			1000L,
			() -> WaypointListDeleteActions.clearUnlockedNow(screen)
		);
		screen.addWaypointWidget(screen.clearUnlockedButton);
		if (screen.mapEditorOnly) {
			screen.clearUnlockedButton.visible = false;
		}
	}

	static void initHiddenColorEditControls(WaypointListScreen screen, int btnH) {
		screen.colorEyedropperButton = new UiButton(screen.hsvSquareX + 8 * (btnH + 5), screen.hsvSquareY, 28, btnH, Component.literal("..."), () -> {
			if (screen.isCurrentEditLocked()) {
				return;
			}
			if (screen.colorPickerExpanded && screen.colorPresetEditMode) {
				WaypointListColorPickerController.closeColorPresetEditor(screen);
			}
			if (screen.colorPickerExpanded && !screen.colorPickerClosing) {
				WaypointListColorPickerController.closeExpandedColorPicker(screen);
			} else {
				WaypointListColorPickerController.openExpandedColorPicker(screen);
			}
			if (screen.colorHexField != null && screen.colorPickerExpanded) {
				WaypointListColorPickerController.syncHexFieldToCurrentColor(screen);
				screen.setFocused(screen.colorHexField);
				screen.colorHexField.setFocused(true);
				screen.colorHexField.setHighlightPos(0);
				screen.colorHexField.setCursorPosition(screen.colorHexField.getValue().length());
			}
		}, true);
		screen.colorEyedropperButton.visible = false;
		screen.colorEyedropperButton.active = false;
		screen.addWaypointWidget(screen.colorEyedropperButton);

		screen.colorHexField = new EditBox(screen.waypointListFont(), screen.hsvSquareX, screen.hsvSquareY, 100, btnH, Component.literal("Hex Color"));
		screen.colorHexField.setMaxLength(64);
		com.wwaypoints.client.compat.EditBoxCompat.setFilter(screen.colorHexField, HexColorText::isValidEdit);
		screen.colorHexField.setValue(HexColorText.format(screen.currentColorRgb));
		screen.colorHexField.setResponder(screen::applyHexColorIfValid);
		screen.colorHexField.visible = false;
		screen.colorHexField.active = false;
		screen.addWaypointWidget(screen.colorHexField);

		screen.fillOpacityPercentField = new EditBox(screen.waypointListFont(), screen.hsvSquareX, screen.hsvSquareY, 44, btnH, Component.literal("Fill opacity percent"));
		screen.fillOpacityPercentField.setMaxLength(3);
		com.wwaypoints.client.compat.EditBoxCompat.setCentered(screen.fillOpacityPercentField, true);
		com.wwaypoints.client.compat.EditBoxCompat.setFilter(screen.fillOpacityPercentField, WaypointListRenderUtil::isOpacityPercentText);
		screen.fillOpacityPercentField.setResponder(value -> WaypointListBlockOpacityController.applyOpacityPercentField(screen, false, value));
		screen.fillOpacityPercentField.visible = false;
		screen.fillOpacityPercentField.active = false;
		screen.addWaypointWidget(screen.fillOpacityPercentField);

		screen.outlineOpacityPercentField = new EditBox(screen.waypointListFont(), screen.hsvSquareX, screen.hsvSquareY, 44, btnH, Component.literal("Outline opacity percent"));
		screen.outlineOpacityPercentField.setMaxLength(3);
		com.wwaypoints.client.compat.EditBoxCompat.setCentered(screen.outlineOpacityPercentField, true);
		com.wwaypoints.client.compat.EditBoxCompat.setFilter(screen.outlineOpacityPercentField, WaypointListRenderUtil::isOpacityPercentText);
		screen.outlineOpacityPercentField.setResponder(value -> WaypointListBlockOpacityController.applyOpacityPercentField(screen, true, value));
		screen.outlineOpacityPercentField.visible = false;
		screen.outlineOpacityPercentField.active = false;
		screen.addWaypointWidget(screen.outlineOpacityPercentField);
	}

	static int initPrimaryEditFields(
		WaypointListScreen screen,
		WaypointListInitLayout.TopFields layout,
		int fieldHeight,
		int baseBtnH,
		int rowGap
	) {
		screen.nameField = new EditBox(screen.waypointListFont(), layout.nameX(), layout.nameY(), layout.nameW(), fieldHeight, Component.literal("Name"));
		screen.baseNameFieldX = layout.nameX();
		screen.baseNameFieldW = layout.nameW();
		screen.nameField.setHint(Component.empty());
		screen.nameField.setSuggestion("");
		com.wwaypoints.client.compat.EditBoxCompat.setCentered(screen.nameField, false);
		screen.nameField.setResponder(screen::onNameFieldChanged);
		screen.addWaypointWidget(screen.nameField);

		screen.xField = new EditBox(screen.waypointListFont(), layout.xX(), layout.coordY(), layout.coordW(), fieldHeight, Component.empty());
		screen.yField = new EditBox(screen.waypointListFont(), layout.yX(), layout.coordY(), layout.coordW(), fieldHeight, Component.empty());
		screen.zField = new EditBox(screen.waypointListFont(), layout.zX(), layout.coordY(), layout.coordW(), fieldHeight, Component.empty());
		screen.xField.setHint(Component.empty());
		screen.yField.setHint(Component.empty());
		screen.zField.setHint(Component.empty());
		screen.xField.setSuggestion("");
		screen.yField.setSuggestion("");
		screen.zField.setSuggestion("");
		com.wwaypoints.client.compat.EditBoxCompat.setFilter(screen.xField, WaypointListCoordinateFields::isCoordinateFieldValue);
		com.wwaypoints.client.compat.EditBoxCompat.setFilter(screen.yField, WaypointListCoordinateFields::isYCoordinateFieldValue);
		com.wwaypoints.client.compat.EditBoxCompat.setFilter(screen.zField, WaypointListCoordinateFields::isCoordinateFieldValue);
		com.wwaypoints.client.compat.EditBoxCompat.setCentered(screen.xField, true);
		com.wwaypoints.client.compat.EditBoxCompat.setCentered(screen.yField, true);
		com.wwaypoints.client.compat.EditBoxCompat.setCentered(screen.zField, true);
		screen.xField.setResponder(v -> screen.onCoordsChanged());
		screen.yField.setResponder(v -> screen.onCoordsChanged());
		screen.zField.setResponder(v -> screen.onCoordsChanged());
		screen.addWaypointWidget(screen.xField);
		screen.addWaypointWidget(screen.yField);
		screen.addWaypointWidget(screen.zField);

		screen.copyCoordsButton = new UiTextureButton(
			layout.copyX(),
			layout.coordY(),
			layout.copyW(),
			baseBtnH,
			Component.literal(layout.copyHasLabel() ? "Copy Coords" : "Copy Coordinates"),
			() -> PresetLibraryScreen.COPY_ICON,
			16,
			2,
			screen::copySelectedCoordsToClipboard
		).withStrongChrome().withIconTint(() -> screen.copyCoordsButton != null && screen.copyCoordsButton.active ? 0xFFFFFFFF : 0xFF6B7480);
		if (layout.copyHasLabel()) {
			((UiTextureButton)screen.copyCoordsButton).withTextLabel();
		}
		screen.addWaypointWidget(screen.copyCoordsButton);
		int y = layout.nextY();
		screen.customizeHeaderY = y + rowGap;

		int visibilityToggleRight = screen.detailsLeft + screen.detailsWidth - 6;
		int visibilityToggleWidth = Math.max(112, ToggleRowWidget.minimumWidthForFullLabel("Visible", true));
		screen.waypointVisibleToggle = new ToggleRowWidget(
			visibilityToggleRight - visibilityToggleWidth,
			screen.modeHintY + 3,
			visibilityToggleWidth,
			baseBtnH,
			"Visible",
			screen::isCurrentWaypointVisible,
			screen::toggleCurrentWaypointVisible,
			(guiGraphics, iconX, iconY, size, active) -> WaypointDetailsPanelRenderer.renderEyeToggleIcon(guiGraphics, iconX, iconY, size, active, screen.isCurrentWaypointVisible())
		);
		screen.addWaypointWidget(screen.waypointVisibleToggle);
		return y;
	}

	static void initEditCardGeometry(
		WaypointListScreen screen,
		boolean compact,
		int rowGap,
		int detailsScrollBottom,
		int preferredPicker,
		int labelCardW,
		int blockCardW,
		int labelCardX,
		int blockCardX,
		int cardTop,
		int cardPad,
		int extrasW,
		int pickerGap
	) {
		int maxPicker = Math.max(60, labelCardW - cardPad * 2 - extrasW);
		screen.hsvSquareSize = Math.min(preferredPicker, maxPicker);
		screen.hsvSquareX = labelCardX + cardPad;
		screen.hsvSquareY = cardTop + com.wwaypoints.client.UiScale.s(compact ? 96 : 110, screen.uiScale, 70);
		screen.hsvHueX = screen.hsvSquareX + screen.hsvSquareSize + pickerGap;
		screen.hsvHueY = screen.hsvSquareY;
		screen.customizePickerTotalW = screen.hsvSquareSize + extrasW;

		screen.propertiesPanelLeft = screen.detailsLeft;
		screen.propertiesPanelTop = cardTop + com.wwaypoints.client.UiScale.s(compact ? 235 : 244, screen.uiScale, 182);
		screen.propertiesPanelWidth = screen.detailsWidth;
		screen.propertiesPanelBottom = screen.propertiesPanelTop;

		screen.detailsScrollLeft = screen.detailsLeft;
		screen.detailsScrollWidth = screen.detailsWidth;
		screen.customizeSettingsX = blockCardX;
		screen.customizeSettingsW = blockCardW;
		screen.detailsScrollTop = cardTop;
		screen.detailsScrollBottom = Math.max(screen.detailsScrollTop, detailsScrollBottom);
		screen.detailsScrollState.clear();
		screen.detailsScroll = 0.0;
		screen.settingsRowGap = rowGap;

		screen.baseHsvSquareX = screen.hsvSquareX;
		screen.baseHsvHueX = screen.hsvHueX;
		screen.baseCustomizeSettingsX = screen.customizeSettingsX;
		screen.baseCustomizeSettingsW = screen.customizeSettingsW;
		screen.baseDetailsScrollLeft = screen.detailsScrollLeft;
		screen.baseDetailsScrollWidth = screen.detailsScrollWidth;
	}

	static void initLabelPresetControls(WaypointListScreen screen, int btnH) {
		WaypointDetailsControlsFactory.LabelPresetControls controls = WaypointDetailsControlsFactory.labelPresetControls(
			screen.detailsScrollLeft,
			screen.detailsScrollTop,
			screen.detailsScrollWidth,
			btnH,
			screen.waypointListFont(),
			WaypointListStyleEditingController.currentSourcePreset(screen),
			() -> WaypointListBlockLabelEditActions.isLabelEnabled(screen),
			() -> WaypointListBlockLabelEditActions.toggleLabelEnabled(screen),
			preset -> WaypointListStyleEditingController.labelPresetDropdownText(screen, preset),
			preset -> WaypointListStylistPresetActions.applyPresetToCurrentSelection(screen, preset),
			() -> WaypointListStyleEditingController.openPresetLibrary(screen),
			screen::addWaypointWidget,
			(widget, column) -> WaypointListDetailsStateController.registerDetailsScrollWidget(screen, widget, column)
		);
		screen.labelHeaderWidget = controls.labelHeaderWidget();
		screen.labelToggleRow = controls.labelToggleRow();
		screen.colorCaptionWidget = controls.colorCaptionWidget();
		screen.presetCaptionWidget = controls.presetCaptionWidget();
		screen.labelPresetDropdown = controls.labelPresetDropdown();
		screen.managePresetsButton = controls.managePresetsButton();
	}

	static void initLabelIconControls(WaypointListScreen screen, int btnH) {
		WaypointDetailsControlsFactory.LabelIconControls controls = WaypointDetailsControlsFactory.labelIconControls(
			screen.detailsScrollLeft,
			screen.detailsScrollTop,
			screen.detailsScrollWidth,
			btnH,
			screen.waypointListFont(),
			WaypointListIconDropdownState.currentQuickIconSource(screen),
			source -> WaypointListLabelStyleActions.setQuickIconSource(screen, source),
			WaypointListIconDropdownState.pinnedBlockIconValues(screen),
			WaypointListIconDropdownState.currentBlockIconDropdownValue(screen),
			id -> WaypointListIconDropdownState.blockIconDropdownLabel(screen, id),
			id -> WaypointIcons.stack(WaypointListIconDropdownState.resolveBlockDropdownIconId(screen, id)),
			iconId -> WaypointListLabelStyleActions.setQuickBlockIconId(screen, iconId),
			WaypointListIconDropdownState.pinnedCustomIconValues(screen),
			WaypointListIconDropdownState.currentCustomIconDropdownValue(screen),
			WaypointListIconDropdownState::customIconDropdownLabel,
			filename -> WaypointListLabelStyleActions.setQuickCustomIconFile(screen, filename),
			() -> WaypointListLabelStyleActions.openQuickIconValuePicker(screen),
			screen::addWaypointWidget,
			(widget, column) -> WaypointListDetailsStateController.registerDetailsScrollWidget(screen, widget, column)
		);
		screen.iconTypeCaptionWidget = controls.iconTypeCaptionWidget();
		screen.labelIconTypeDropdown = controls.labelIconTypeDropdown();
		screen.blockIconCaptionWidget = controls.blockIconCaptionWidget();
		screen.blockIconDropdown = controls.blockIconDropdown();
		screen.customIconDropdown = controls.customIconDropdown();
		screen.initialIconPreviewAnchor = controls.initialIconPreviewAnchor();
		screen.labelIconValueButton = controls.labelIconValueButton();
	}

	static void initLabelBehaviorControls(WaypointListScreen screen, int btnH) {
		WaypointDetailsControlsFactory.LabelBehaviorControls controls = WaypointDetailsControlsFactory.labelBehaviorControls(
			screen.detailsScrollLeft,
			screen.detailsScrollTop,
			screen.detailsScrollWidth,
			btnH,
			() -> WaypointListLabelStyleActions.openWaypointLabelCustomize(screen),
			screen.getCurrentEditLabelType(),
			screen::setEditLabelType,
			WaypointListDisplayText.iconLabel(screen.getCurrentEditIconId()),
			() -> WaypointListLabelStyleActions.toggleIcon(screen),
			screen::getCurrentEditIconId,
			() -> WaypointListBlockLabelEditActions.getSelectedIconScale(screen),
			value -> WaypointListBlockLabelEditActions.setSelectedIconScale(screen, value),
			value -> WaypointListBlockLabelEditActions.labelScaleOverrideLabel(screen, value),
			WaypointsClient.getConfig().iconScale,
			() -> WaypointListBlockLabelEditActions.getCurrentEditShowDistanceEffective(screen),
			() -> WaypointListBlockLabelEditActions.toggleShowDistance(screen),
			() -> WaypointListBlockLabelEditActions.getCurrentEditLabelFadeStartEffective(screen),
			() -> WaypointListBlockLabelEditActions.getCurrentEditLabelFadeEndEffective(screen),
			(startBlocks, endBlocks) -> WaypointListBlockLabelEditActions.setCurrentEditLabelFadeRange(screen, startBlocks, endBlocks),
			() -> WaypointListBlockLabelEditActions.labelFadeRangeLabel(screen),
			() -> WaypointListBlockLabelEditActions.defaultLabelFadeStartForSelected(screen),
			() -> WaypointListBlockLabelEditActions.defaultLabelFadeEndForSelected(screen),
			screen::addWaypointWidget,
			(widget, column) -> WaypointListDetailsStateController.registerDetailsScrollWidget(screen, widget, column)
		);
		screen.labelCustomizeButton = controls.labelCustomizeButton();
		screen.labelTypeDropdown = controls.labelTypeDropdown();
		screen.iconButton = controls.iconButton();
		screen.iconScaleSlider = controls.iconScaleSlider();
		screen.showDistanceRow = controls.showDistanceRow();
		screen.labelFadeRangeSlider = controls.labelFadeRangeSlider();
	}

	static void initBlockAndFullWidthControls(WaypointListScreen screen, int btnH) {
		WaypointDetailsControlsFactory.BlockAndFullControls controls = WaypointDetailsControlsFactory.blockAndFullControls(
			screen.detailsScrollLeft,
			screen.detailsScrollTop,
			screen.detailsScrollWidth,
			btnH,
			() -> WaypointListBlockLabelEditActions.isBlockEnabled(screen),
			() -> WaypointListBlockLabelEditActions.toggleBlockEnabled(screen),
			() -> WaypointListBlockLabelEditActions.getCurrentEditRenderThroughWallsEffective(screen),
			() -> WaypointListBlockLabelEditActions.toggleRenderThroughBlocks(screen),
			() -> WaypointListBlockLabelEditActions.getSelectedOutlineThickness(screen),
			value -> WaypointListBlockLabelEditActions.setSelectedOutlineThickness(screen, value),
			value -> WaypointListBlockLabelEditActions.outlineThicknessLabel(screen, value),
			WaypointsClient.getConfig().outlineThickness,
			screen.openClumpToggleButton,
			new FolderKeybindRowWidget(
				screen.detailsScrollLeft,
				screen.detailsScrollTop,
				screen.detailsScrollWidth,
				btnH,
				() -> screen.selected != null ? screen.selected.getFolderNavigationKeybind() : null,
				() -> screen.folderKeybindCaptureActive,
				() -> WaypointFolderKeybindCaptureController.begin(screen)
			),
			screen::isCurrentLockEnabled,
			screen::toggleCurrentLock,
			(guiGraphics, x, y, size, active) -> WaypointDetailsPanelRenderer.renderLockToggleIcon(guiGraphics, WaypointListScreen.LOCK_ICON_TEX, x, y, size, active),
			screen.groupCollapseDistanceSlider,
			screen::addWaypointWidget,
			(widget, column) -> WaypointListDetailsStateController.registerDetailsScrollWidget(screen, widget, column)
		);
		screen.settingsGroupSpacer = controls.settingsGroupSpacer();
		screen.blockHeaderWidget = controls.blockHeaderWidget();
		screen.blockToggleRow = controls.blockToggleRow();
		screen.throughWallsRow = controls.throughWallsRow();
		screen.outlineThicknessSlider = controls.outlineThicknessSlider();
		screen.folderKeybindRow = controls.folderKeybindRow();
		screen.lockedToggleRow = controls.lockedToggleRow();
	}

	static void restoreSelectionStateAfterInit(
		WaypointListScreen screen,
		boolean prevInitialized,
		String prevSelectedId,
		String prevName,
		String prevX,
		String prevY,
		String prevZ,
		float prevHue,
		float prevSat,
		float prevVal
	) {
		String targetId = null;
		boolean restoreCreate = false;
		if (screen.resumeSelectedId != null) {
			targetId = screen.resumeSelectedId;
		} else if (screen.resumeCreateMode) {
			restoreCreate = true;
		} else if (screen.initialSelectedId != null) {
			targetId = screen.initialSelectedId;
		} else if (prevSelectedId != null) {
			targetId = prevSelectedId;
		} else if (prevInitialized) {
			restoreCreate = true;
		}

		if (targetId != null) {
			com.wwaypoints.client.Waypoint initial = WaypointsClient.waypointManager.getById(targetId);
			if (initial != null) {
				screen.selectWaypoint(initial);
			} else {
				restoreCreate = true;
			}
		}

		if (restoreCreate) {
			screen.clearMultiSelection();
			screen.selected = null;
			screen.selectedSnapshot = null;
			screen.dirty = false;
			screen.suppressFieldUpdates = true;
			screen.nameField.setValue(prevName != null ? prevName : "");
			screen.xField.setValue(prevX != null ? prevX : "");
			screen.yField.setValue(prevY != null ? prevY : "");
			screen.zField.setValue(prevZ != null ? prevZ : "");
			screen.suppressFieldUpdates = false;
			WaypointListColorPickerController.setCurrentHsv(screen, prevHue, prevSat, prevVal, false);

			if (screen.minecraftClient() != null && screen.minecraftClient().player != null
				&& (prevX == null || prevX.isBlank())
				&& (prevY == null || prevY.isBlank())
				&& (prevZ == null || prevZ.isBlank())
			) {
				screen.applyCreateCoordHints(WaypointsClient.standingWaypointPos(screen.minecraftClient().player));
			}
		} else if (screen.selected == null && !prevInitialized) {
			if (screen.initialCreatePreset != null) {
				screen.enterCreateModeFromPreset(screen.initialCreatePreset);
			} else if (screen.initialCreatePos != null) {
				screen.enterCreateModeAt(screen.initialCreatePos);
			} else {
				screen.enterCreateMode(true);
			}
		}
		screen.resumeCreateMode = false;
		screen.resumeSelectedId = null;

		screen.updateActionButtons();
		screen.editUndoCaptured = false;
		if (!prevInitialized && screen.nameField != null) {
			screen.setFocused(screen.nameField);
			screen.nameField.setFocused(true);
			screen.nameField.setCursorPosition(screen.nameField.getValue().length());
		}
	}
}







