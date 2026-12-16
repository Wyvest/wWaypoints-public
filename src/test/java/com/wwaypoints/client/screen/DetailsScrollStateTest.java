package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetailsScrollStateTest {
	@Test
	void addCapturesInitialWidgetStateAndColumn() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 2, 3, 4);
		WidgetVisibility.set(widget, true);
		widget.active = false;

		state.add(widget, DetailsColumn.BLOCK, 42);

		assertFalse(state.isEmpty());
		assertEquals(1, state.widgets().size());
		assertEquals(DetailsColumn.BLOCK, state.column(widget));
		assertEquals(42, state.baseY(widget));
		assertEquals(42, state.baseYOr(widget, 99));
		assertTrue(state.desiredVisible(widget));
		assertFalse(state.desiredActive(widget));
	}

	@Test
	void defaultsMissingWidgetsToCurrentWidgetStateAndLabelColumn() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 2, 3, 4);
		WidgetVisibility.set(widget, false);
		widget.active = true;

		assertEquals(DetailsColumn.LABEL, state.column(widget));
		assertNull(state.baseY(widget));
		assertEquals(99, state.baseYOr(widget, 99));
		assertFalse(state.desiredVisible(widget));
		assertTrue(state.desiredActive(widget));
	}

	@Test
	void snapshotUpdatesDesiredStateWithoutChangingBaseYOrColumn() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 2, 3, 4);

		state.add(widget, null, 42);
		WidgetVisibility.set(widget, false);
		widget.active = true;
		state.snapshotDesiredState();

		assertEquals(DetailsColumn.LABEL, state.column(widget));
		assertEquals(42, state.baseY(widget));
		assertFalse(state.desiredVisible(widget));
		assertTrue(state.desiredActive(widget));
	}

	@Test
	void clearRemovesAllRememberedState() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 2, 3, 4);

		state.add(widget, DetailsColumn.FULL, 42);
		state.clear();

		assertTrue(state.isEmpty());
		assertEquals(DetailsColumn.LABEL, state.column(widget));
		assertNull(state.baseY(widget));
	}

	@Test
	void applyScrollPositionsMovesWidgetAndKeepsVisibleActiveInsideViewport() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget widget = new SpacerWidget(1, 0, 3, 10);
		WidgetVisibility.set(widget, true);
		widget.active = true;

		state.add(widget, DetailsColumn.LABEL, 42);
		state.applyScrollPositions(2.4, 30, 60);

		assertEquals(40, widget.getY());
		assertTrue(WidgetVisibility.get(widget));
		assertTrue(widget.active);
	}

	@Test
	void applyScrollPositionsUsesExistingInclusiveViewportEdges() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget topEdge = new SpacerWidget(1, 0, 3, 10);
		SpacerWidget bottomEdge = new SpacerWidget(1, 0, 3, 10);
		SpacerWidget above = new SpacerWidget(1, 0, 3, 10);
		SpacerWidget below = new SpacerWidget(1, 0, 3, 10);

		state.add(topEdge, null, 20);
		state.add(bottomEdge, null, 60);
		state.add(above, null, 19);
		state.add(below, null, 61);
		state.applyScrollPositions(0.0, 30, 60);

		assertTrue(WidgetVisibility.get(topEdge));
		assertTrue(WidgetVisibility.get(bottomEdge));
		assertFalse(WidgetVisibility.get(above));
		assertFalse(WidgetVisibility.get(below));
	}

	@Test
	void applyScrollPositionsPreservesDesiredHiddenAndInactiveState() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget hidden = new SpacerWidget(1, 0, 3, 10);
		SpacerWidget inactive = new SpacerWidget(1, 0, 3, 10);
		WidgetVisibility.set(hidden, false);
		hidden.active = true;
		WidgetVisibility.set(inactive, true);
		inactive.active = false;

		state.add(hidden, null, 40);
		state.add(inactive, null, 40);
		state.applyScrollPositions(0.0, 30, 60);

		assertFalse(WidgetVisibility.get(hidden));
		assertTrue(hidden.active);
		assertTrue(WidgetVisibility.get(inactive));
		assertFalse(inactive.active);
	}

	@Test
	void largeLayoutPutsAdvancedRowsInComputedCompactPanelBelowNormalContent() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget label = new SpacerWidget(1, 0, 3, 70);
		SpacerWidget block = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget openClump = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 20);
		openClump.active = true;
		locked.active = true;
		state.add(label, DetailsColumn.LABEL, 100);
		state.add(block, DetailsColumn.BLOCK, 100);
		state.add(openClump, DetailsColumn.FULL, 100);
		state.add(locked, DetailsColumn.FULL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 500;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 270;
		context.footerActionLeft = 360;
		context.largeLayout = true;
		context.clumpAdvancedActive = true;
		context.lockedAdvancedActive = true;
		context.openClumpToggleButton = openClump;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		assertEquals(102, result.detailsScrollContentHeight());
		assertEquals(0.0, result.detailsScroll());
		assertEquals(100, label.getY());
		assertEquals(100, block.getY());
		assertEquals(20, result.compactAdvancedBounds().x());
		assertEquals(214, result.compactAdvancedBounds().y());
		assertEquals(500, result.compactAdvancedBounds().width());
		assertEquals(56, result.compactAdvancedBounds().height());
		assertEquals(34, openClump.getX());
		assertEquals(232, openClump.getWidth());
		assertEquals(244, openClump.getY());
		assertEquals(274, locked.getX());
		assertEquals(232, locked.getWidth());
		assertEquals(244, locked.getY());
		assertTrue(WidgetVisibility.get(openClump));
		assertTrue(openClump.active);
		assertTrue(WidgetVisibility.get(locked));
		assertTrue(locked.active);
	}

	@Test
	void largeLayoutAdvancedRowsUseExplicitSelectionStateWhenSnapshotIsHidden() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget openClump = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 20);
		WidgetVisibility.set(openClump, false);
		openClump.active = false;
		WidgetVisibility.set(locked, false);
		locked.active = false;
		state.add(openClump, DetailsColumn.FULL, 100);
		state.add(locked, DetailsColumn.FULL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 500;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 230;
		context.footerActionLeft = 300;
		context.largeLayout = true;
		context.clumpAdvancedActive = true;
		context.lockedAdvancedActive = true;
		context.openClumpToggleButton = openClump;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.layout(context);

		assertEquals(34, openClump.getX());
		assertEquals(232, openClump.getWidth());
		assertEquals(170, openClump.getY());
		assertTrue(WidgetVisibility.get(openClump));
		assertTrue(openClump.active);
		assertEquals(274, locked.getX());
		assertEquals(232, locked.getWidth());
		assertEquals(170, locked.getY());
		assertTrue(WidgetVisibility.get(locked));
		assertTrue(locked.active);
	}

	@Test
	void largeLayoutPlacesLabelEditorUnderManagePresets() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget preset = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget managePresets = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget labelEditor = new SpacerWidget(1, 0, 3, 20);
		preset.active = true;
		managePresets.active = true;
		labelEditor.active = true;
		state.add(preset, DetailsColumn.LABEL, 100);
		state.add(managePresets, DetailsColumn.LABEL, 100);
		state.add(labelEditor, DetailsColumn.LABEL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 500;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 300;
		context.settingsRowGap = 8;
		context.largeLayout = true;
		context.labelPresetDropdown = preset;
		context.managePresetsButton = managePresets;
		context.labelCustomizeButton = labelEditor;

		WaypointDetailsScrollLayout.layout(context);

		assertEquals(30, preset.getX());
		assertEquals(97, preset.getWidth());
		assertEquals(100, preset.getY());
		assertEquals(139, managePresets.getX());
		assertEquals(112, managePresets.getWidth());
		assertEquals(100, managePresets.getY());
		assertEquals(managePresets.getX(), labelEditor.getX());
		assertEquals(managePresets.getWidth(), labelEditor.getWidth());
		assertEquals(128, labelEditor.getY());
		assertTrue(WidgetVisibility.get(labelEditor));
		assertTrue(labelEditor.active);
	}

	@Test
	void largeLayoutGroupSelectionPlacesCollapseDistanceAndLockedInCompactPanel() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget label = new SpacerWidget(1, 0, 3, 70);
		SpacerWidget collapseDistance = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 20);
		collapseDistance.active = true;
		locked.active = true;
		state.add(label, DetailsColumn.LABEL, 100);
		state.add(collapseDistance, DetailsColumn.FULL, 100);
		state.add(locked, DetailsColumn.FULL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 500;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 240;
		context.footerActionLeft = 300;
		context.largeLayout = true;
		context.groupAdvancedActive = true;
		context.lockedAdvancedActive = true;
		context.groupCollapseDistanceSlider = collapseDistance;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		assertEquals(500, result.compactAdvancedBounds().width());
		assertEquals(184, result.compactAdvancedBounds().y());
		assertEquals(56, result.compactAdvancedBounds().height());
		assertEquals(184, collapseDistance.getX());
		assertEquals(142, collapseDistance.getWidth());
		assertEquals(214, collapseDistance.getY());
		assertTrue(WidgetVisibility.get(collapseDistance));
		assertTrue(collapseDistance.active);
		assertEquals(336, locked.getX());
		assertEquals(170, locked.getWidth());
		assertEquals(214, locked.getY());
		assertTrue(collapseDistance.getX() - 34 <= 160);
		assertTrue(locked.getWidth() >= 170);
		assertTrue(WidgetVisibility.get(locked));
		assertTrue(locked.active);
	}

	@Test
	void largeLayoutGroupSliderUsesExtraWidthBeforeLockedSlot() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget label = new SpacerWidget(1, 0, 3, 70);
		SpacerWidget collapseDistance = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 20);
		collapseDistance.active = true;
		locked.active = true;
		state.add(label, DetailsColumn.LABEL, 100);
		state.add(collapseDistance, DetailsColumn.FULL, 100);
		state.add(locked, DetailsColumn.FULL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 1200;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 240;
		context.footerActionLeft = 300;
		context.largeLayout = true;
		context.groupAdvancedActive = true;
		context.lockedAdvancedActive = true;
		context.groupCollapseDistanceSlider = collapseDistance;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		assertEquals(1200, result.compactAdvancedBounds().width());
		assertEquals(184, collapseDistance.getX());
		assertEquals(822, collapseDistance.getWidth());
		assertEquals(1016, locked.getX());
		assertEquals(190, locked.getWidth());
		assertTrue(collapseDistance.getWidth() > 800);
		assertTrue(WidgetVisibility.get(locked));
	}

	@Test
	void largeLayoutCompactAdvancedPanelUsesFooterTopWhenScrollBottomIsTooShort() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget label = new SpacerWidget(1, 0, 3, 70);
		SpacerWidget block = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget openClump = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 20);
		openClump.active = true;
		locked.active = true;
		state.add(label, DetailsColumn.LABEL, 100);
		state.add(block, DetailsColumn.BLOCK, 100);
		state.add(openClump, DetailsColumn.FULL, 100);
		state.add(locked, DetailsColumn.FULL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 500;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 230;
		context.footerActionLeft = 360;
		context.footerActionTop = 350;
		context.largeLayout = true;
		context.clumpAdvancedActive = true;
		context.lockedAdvancedActive = true;
		context.openClumpToggleButton = openClump;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		assertEquals(236, result.compactAdvancedBounds().y());
		assertEquals(104, result.compactAdvancedBounds().height());
		assertEquals(266, openClump.getY());
		assertEquals(266, locked.getY());
		assertTrue(WidgetVisibility.get(openClump));
		assertTrue(WidgetVisibility.get(locked));
	}

	@Test
	void largeLayoutClumpAdvancedClearsOpenLabelEditorButton() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget label = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget block = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget labelCustomize = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget openClump = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 20);
		labelCustomize.active = true;
		openClump.active = true;
		locked.active = true;
		state.add(label, DetailsColumn.LABEL, 100);
		state.add(block, DetailsColumn.BLOCK, 100);
		state.add(labelCustomize, DetailsColumn.LABEL, 100);
		state.add(openClump, DetailsColumn.FULL, 100);
		state.add(locked, DetailsColumn.FULL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 500;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 230;
		context.propertiesPanelTop = 310;
		context.footerActionLeft = 360;
		context.footerActionTop = 350;
		context.largeLayout = true;
		context.clumpAdvancedActive = true;
		context.lockedAdvancedActive = true;
		context.labelCustomizeButton = labelCustomize;
		context.openClumpToggleButton = openClump;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		assertTrue(result.compactAdvancedBounds().height() >= 44);
		assertTrue(result.compactAdvancedBounds().y() >= labelCustomize.getY() + labelCustomize.getHeight() + 24);
		assertTrue(locked.getY() >= result.compactAdvancedBounds().y());
		assertTrue(locked.getY() + locked.getHeight() <= result.compactAdvancedBounds().bottom());
		assertTrue(WidgetVisibility.get(openClump));
		assertTrue(WidgetVisibility.get(locked));
	}

	@Test
	void largeLayoutNormalWaypointPlacesLockedInLoweredCompactPanel() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget label = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget block = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 20);
		locked.active = true;
		state.add(label, DetailsColumn.LABEL, 100);
		state.add(block, DetailsColumn.BLOCK, 100);
		state.add(locked, DetailsColumn.FULL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 500;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 230;
		context.footerActionLeft = 360;
		context.footerActionTop = 350;
		context.largeLayout = true;
		context.lockedAdvancedActive = true;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		assertEquals(236, result.compactAdvancedBounds().y());
		assertEquals(104, result.compactAdvancedBounds().height());
		assertEquals(34, locked.getX());
		assertEquals(472, locked.getWidth());
		assertEquals(266, locked.getY());
		assertTrue(WidgetVisibility.get(locked));
		assertTrue(locked.active);
	}

	@Test
	void mapEditorNormalWaypointAdvancedClearsOpenLabelEditorButton() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget label = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget block = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget labelCustomize = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 20);
		labelCustomize.active = true;
		locked.active = true;
		state.add(label, DetailsColumn.LABEL, 100);
		state.add(block, DetailsColumn.BLOCK, 100);
		state.add(labelCustomize, DetailsColumn.LABEL, 100);
		state.add(locked, DetailsColumn.FULL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 500;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 230;
		context.propertiesPanelTop = 310;
		context.footerActionLeft = 360;
		context.footerActionTop = 350;
		context.mapEditorOnly = true;
		context.lockedAdvancedActive = true;
		context.labelCustomizeButton = labelCustomize;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		assertTrue(result.compactAdvancedBounds().height() >= 44);
		assertTrue(result.compactAdvancedBounds().y() >= labelCustomize.getY() + labelCustomize.getHeight() + 24);
		assertTrue(locked.getY() >= result.compactAdvancedBounds().y());
		assertTrue(locked.getY() + locked.getHeight() <= result.compactAdvancedBounds().bottom());
		assertTrue(WidgetVisibility.get(locked));
	}

	@Test
	void largeLayoutAdvancedPanelClearsManualBlockOpacityRows() {
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget label = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget throughWalls = new SpacerWidget(1, 0, 320, 20);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 20);
		label.active = true;
		throughWalls.active = true;
		locked.active = true;
		state.add(label, DetailsColumn.LABEL, 100);
		state.add(throughWalls, DetailsColumn.BLOCK, 100);
		state.add(locked, DetailsColumn.FULL, 100);

		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = 20;
		context.detailsScrollWidth = 700;
		context.detailsScrollTop = 100;
		context.detailsScrollBottom = 230;
		context.footerActionTop = 350;
		context.largeLayout = true;
		context.lockedAdvancedActive = true;
		context.throughWallsRow = throughWalls;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		int opacityRowsBottom = throughWalls.getY() + throughWalls.getHeight() + 34 + 54 + 36;
		assertTrue(result.compactAdvancedBounds().y() >= opacityRowsBottom + 10);
		assertTrue(WidgetVisibility.get(locked));
	}

	@Test
	void compactLarge1080pCreateDetailsFitWithoutScrollOrClippedPreview() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(640, 360, 1.0f, true);
		WaypointListInitLayout.Content content = WaypointListInitLayout.content(frame, 1.0f, 51, 9);
		WaypointListInitLayout.TopFields fields = WaypointListInitLayout.topFields(frame, content, 58);
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget labelHeader = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget labelToggle = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget colorCaption = new SpacerWidget(1, 0, 3, 9);
		SpacerWidget presetCaption = new SpacerWidget(1, 0, 3, 9);
		SpacerWidget presetDropdown = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget managePresets = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget iconTypeCaption = new SpacerWidget(1, 0, 3, 9);
		SpacerWidget iconTypeDropdown = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget previewCaption = new SpacerWidget(1, 0, 3, 9);
		SpacerWidget initialPreview = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget labelCustomize = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget labelFadeRange = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget blockHeader = new SpacerWidget(1, 0, 3, 20);
		SpacerWidget blockToggle = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget throughWalls = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget labelIconValueButton = new SpacerWidget(1, 0, 3, 18);
		state.add(labelHeader, DetailsColumn.LABEL, fields.nextY());
		state.add(labelToggle, DetailsColumn.LABEL, fields.nextY());
		state.add(colorCaption, DetailsColumn.LABEL, fields.nextY());
		state.add(presetCaption, DetailsColumn.LABEL, fields.nextY());
		state.add(presetDropdown, DetailsColumn.LABEL, fields.nextY());
		state.add(managePresets, DetailsColumn.LABEL, fields.nextY());
		state.add(iconTypeCaption, DetailsColumn.LABEL, fields.nextY());
		state.add(iconTypeDropdown, DetailsColumn.LABEL, fields.nextY());
		state.add(previewCaption, DetailsColumn.LABEL, fields.nextY());
		state.add(initialPreview, DetailsColumn.LABEL, fields.nextY());
		state.add(labelCustomize, DetailsColumn.LABEL, fields.nextY());
		state.add(labelFadeRange, DetailsColumn.LABEL, fields.nextY());
		state.add(blockHeader, DetailsColumn.BLOCK, fields.nextY());
		state.add(blockToggle, DetailsColumn.BLOCK, fields.nextY());
		state.add(throughWalls, DetailsColumn.BLOCK, fields.nextY());

		WaypointDetailsScrollLayout.Context context = compactLarge1080pContext(frame, content, fields, state);
		context.labelHeaderWidget = labelHeader;
		context.labelToggleRow = labelToggle;
		context.colorCaptionWidget = colorCaption;
		context.presetCaptionWidget = presetCaption;
		context.labelPresetDropdown = presetDropdown;
		context.managePresetsButton = managePresets;
		context.iconTypeCaptionWidget = iconTypeCaption;
		context.labelIconTypeDropdown = iconTypeDropdown;
		context.blockIconCaptionWidget = previewCaption;
		context.initialIconPreviewAnchor = initialPreview;
		context.labelCustomizeButton = labelCustomize;
		context.labelIconValueButton = labelIconValueButton;
		context.blockHeaderWidget = blockHeader;
		context.blockToggleRow = blockToggle;
		context.throughWallsRow = throughWalls;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		assertFalse(WaypointListViewportModel.detailsCanScroll(result.detailsScrollContentHeight(), context.detailsScrollTop, context.detailsScrollBottom));
		assertEquals(0.0, result.detailsScroll());
		assertTrue(initialPreview.getY() + initialPreview.getHeight() <= context.detailsScrollBottom);
		assertTrue(labelFadeRange.getY() + labelFadeRange.getHeight() <= context.detailsScrollBottom);
		assertTrue(throughWalls.getY() + throughWalls.getHeight() <= context.detailsScrollBottom);
	}

	@Test
	void compactLarge1080pEditDetailsFitOpacityRowsAndLockedStripWithoutScroll() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(640, 360, 1.0f, true);
		WaypointListInitLayout.Content content = WaypointListInitLayout.content(frame, 1.0f, 51, 9);
		WaypointListInitLayout.TopFields fields = WaypointListInitLayout.topFields(frame, content, 58);
		DetailsScrollState state = new DetailsScrollState();
		SpacerWidget label = new SpacerWidget(1, 0, 3, 96);
		SpacerWidget throughWalls = new SpacerWidget(1, 0, 3, 18);
		SpacerWidget locked = new SpacerWidget(1, 0, 3, 18);
		throughWalls.active = true;
		locked.active = true;
		state.add(label, DetailsColumn.LABEL, fields.nextY());
		state.add(throughWalls, DetailsColumn.BLOCK, fields.nextY());
		state.add(locked, DetailsColumn.FULL, fields.nextY());

		WaypointDetailsScrollLayout.Context context = compactLarge1080pContext(frame, content, fields, state);
		context.footerActionTop = content.closeY();
		context.lockedAdvancedActive = true;
		context.throughWallsRow = throughWalls;
		context.lockedToggleRow = locked;

		WaypointDetailsScrollLayout.Result result = WaypointDetailsScrollLayout.layout(context);

		boolean tightOpacityRows = throughWalls.getWidth() < 260;
		int opacityRowsBottom = throughWalls.getY()
			+ throughWalls.getHeight()
			+ (tightOpacityRows ? 22 : 34)
			+ (tightOpacityRows ? 44 : 54)
			+ 36;
		assertFalse(WaypointListViewportModel.detailsCanScroll(result.detailsScrollContentHeight(), context.detailsScrollTop, context.detailsScrollBottom));
		assertEquals(0.0, result.detailsScroll());
		assertTrue(result.compactAdvancedBounds().y() >= opacityRowsBottom + 10);
		assertTrue(result.compactAdvancedBounds().bottom() <= content.closeY() - 10);
		assertTrue(locked.getY() >= result.compactAdvancedBounds().y());
		assertTrue(locked.getY() + locked.getHeight() <= result.compactAdvancedBounds().bottom());
		assertTrue(WidgetVisibility.get(locked));
	}

	private static WaypointDetailsScrollLayout.Context compactLarge1080pContext(
		WaypointListInitLayout.Frame frame,
		WaypointListInitLayout.Content content,
		WaypointListInitLayout.TopFields fields,
		DetailsScrollState state
	) {
		WaypointDetailsScrollLayout.Context context = new WaypointDetailsScrollLayout.Context();
		context.detailsScrollState = state;
		context.detailsScrollLeft = frame.detailsLeft();
		context.detailsScrollWidth = frame.detailsWidth();
		context.detailsScrollTop = fields.nextY();
		context.detailsScrollBottom = WaypointListInitLayout.detailsScrollBottom(frame, content);
		context.detailsLeft = frame.detailsLeft();
		context.detailsTop = frame.detailsTop();
		context.settingsRowGap = content.rowGap();
		context.footerActionTop = content.createY();
		context.hsvSquareSize = content.preferredPicker();
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(
			context.detailsScrollLeft,
			context.detailsScrollWidth,
			context.settingsRowGap,
			18,
			false,
			false,
			false
		);
		int swatchAvailable = metrics.labelX + metrics.labelHeaderWidth() - metrics.rowInset - 2 - (metrics.labelX + 14);
		context.colorSwatchSize = WaypointListColorPickerRenderer.swatchSizeForAvailable(false, swatchAvailable, true);
		context.largeLayout = true;
		return context;
	}
}
