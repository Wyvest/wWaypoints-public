package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointDetailsScrollLayout {
	private static final int COMPACT_CARD_INSET = 14;

	private WaypointDetailsScrollLayout() {
	}

	static Result layout(Context c) {
		if (c == null || c.detailsScrollState == null || c.detailsScrollState.isEmpty()) {
			return c != null
				? new Result(c.hsvSquareX, c.hsvSquareY, c.detailsScrollContentHeight, c.detailsScroll, CompactAdvancedBounds.EMPTY)
				: new Result(0, 0, 0, 0.0, CompactAdvancedBounds.EMPTY);
		}
		DetailsLayoutMetrics metrics = DetailsLayoutMetrics.from(
			c.detailsScrollLeft,
			c.detailsScrollWidth,
			c.settingsRowGap,
			c.labelIconValueButton != null ? c.labelIconValueButton.getHeight() : 22,
			c.wideEditor,
			c.commonBulkEditor,
			c.folderEditor
		);
		DetailsLayoutCursor cursor = DetailsLayoutCursor.startAt(c.detailsScrollTop);
		boolean compactAdvancedPanel = compactAdvancedPanelRows(metrics, c);
		boolean pinAdvancedPanel = !compactAdvancedPanel && c.largeLayout && c.advancedPanelTop < c.detailsScrollBottom;
		int hsvSquareX = c.hsvSquareX;
		int hsvSquareY = c.hsvSquareY;
		if (metrics.folderLikeColorEditor && c.colorEyedropperButton != null && c.detailsScrollState.desiredVisible(c.colorEyedropperButton)) {
			hsvSquareX = c.nameField != null ? c.nameField.getX() : c.detailsLeft + 10;
			hsvSquareY = c.nameField != null ? c.nameField.getY() + c.nameField.getHeight() + Math.max(18, metrics.gap + 14) : c.detailsTop + 42;
			cursor.colorRowPlaced = true;
		}
		for (AbstractWidget widget : c.detailsScrollState.widgets()) {
			boolean desiredVisible = c.detailsScrollState.desiredVisible(widget);
			if (!desiredVisible) {
				continue;
			}
			if (widget == c.managePresetsButton && c.labelPresetDropdown != null && c.detailsScrollState.desiredVisible(c.labelPresetDropdown)) {
				continue;
			}
			if (widget == c.labelToggleRow && c.labelHeaderWidget != null && c.detailsScrollState.desiredVisible(c.labelHeaderWidget)) {
				continue;
			}
			if (widget == c.blockToggleRow && c.blockHeaderWidget != null && c.detailsScrollState.desiredVisible(c.blockHeaderWidget)) {
				continue;
			}
			if (widget == c.settingsGroupSpacer) {
				continue;
			}
			if (compactAdvancedPanel && isAdvancedWidget(widget, c)) {
				continue;
			}
			if (metrics.folderLikeColorEditor && widget != c.lockedToggleRow && widget != c.folderKeybindRow) {
				if (widget == c.groupCollapseDistanceSlider || widget == c.openClumpToggleButton || widget == c.deleteOnArrivalToggleButton || widget == c.propertiesHeaderWidget) {
					continue;
				}
			}
			SpecialResult special = layoutSpecialDetailsWidget(widget, metrics, cursor, c, hsvSquareX, hsvSquareY);
			hsvSquareX = special.hsvSquareX();
			hsvSquareY = special.hsvSquareY();
			if (!special.handled()) {
				layoutGenericDetailsWidget(widget, metrics, cursor, c, pinAdvancedPanel);
			}
		}
		if (c.labelCustomizeButton != null && c.detailsScrollState.desiredVisible(c.labelCustomizeButton)) {
			int presetDropdownY = c.labelPresetDropdown != null
				? c.detailsScrollState.baseYOr(c.labelPresetDropdown, c.detailsScrollTop + 30)
				: c.detailsScrollTop + 30;
			int editorY = metrics.labelCustomizeY(c.detailsScrollTop, presetDropdownY, c.propertiesPanelTop, c.labelCustomizeButton.getHeight());
			if (largeInlineLabelEditor(c)) {
				editorY = c.detailsScrollState.baseYOr(c.managePresetsButton, presetDropdownY) + c.managePresetsButton.getHeight() + Math.max(6, metrics.gap);
				c.labelCustomizeButton.setX(c.managePresetsButton.getX());
				c.labelCustomizeButton.setWidth(c.managePresetsButton.getWidth());
			} else {
				if ((c.largeLayout || c.mapEditorOnly) && !c.wideEditor) {
					editorY -= 14;
				}
				c.labelCustomizeButton.setX(metrics.labelCustomizeX());
				c.labelCustomizeButton.setWidth(metrics.labelCustomizeWidth());
			}
			c.detailsScrollState.putBaseY(c.labelCustomizeButton, editorY);
			cursor.advanceAfterLabelCustomize(c.wideEditor, editorY, c.labelCustomizeButton.getHeight(), metrics.gap);
		}
		int yEnd = Math.max(cursor.blockY, cursor.labelY);
		int contentHeight = Math.max(0, yEnd - metrics.gap - c.detailsScrollTop + 6);
		double scroll = WaypointListViewportModel.clampDetailsScroll(c.detailsScroll, contentHeight, c.detailsScrollTop, c.detailsScrollBottom);
		CompactAdvancedBounds compactBounds = CompactAdvancedBounds.EMPTY;
		if (compactAdvancedPanel) {
			compactBounds = compactAdvancedBounds(metrics, c, yEnd, scroll);
			layoutCompactAdvancedPanelRows(metrics, c, compactBounds, scroll);
		}
		c.detailsScrollState.applyScrollPositions(scroll, c.detailsScrollTop, c.detailsScrollBottom);
		if (compactAdvancedPanel) {
			applyCompactAdvancedPositions(c, compactBounds);
		} else if (pinAdvancedPanel) {
			applyPinnedAdvancedPositions(c);
		}
		int visualHsvSquareY = (int)Math.round(hsvSquareY - scroll);
		return new Result(hsvSquareX, visualHsvSquareY, contentHeight, scroll, compactBounds);
	}

	private static SpecialResult layoutSpecialDetailsWidget(
		AbstractWidget widget,
		DetailsLayoutMetrics metrics,
		DetailsLayoutCursor cursor,
		Context c,
		int hsvSquareX,
		int hsvSquareY
	) {
		if (widget == c.colorCaptionWidget) {
			layoutDetailsCaption(widget, metrics, cursor, c);
			if (!cursor.colorRowPlaced && c.hsvSquareSize > 0) {
				hsvSquareX = metrics.labelX + metrics.rowInset;
				hsvSquareY = cursor.takeColorRowY(c.colorSwatchSize, metrics.gap, compactAdvancedPanelRows(metrics, c) ? 10 : 14);
			}
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if (metrics.wideEditor
			&& !metrics.commonBulkEditor
			&& (widget == c.presetCaptionWidget || widget == c.iconTypeCaptionWidget)
			&& !cursor.colorRowPlaced
			&& c.colorEyedropperButton != null
			&& c.detailsScrollState.desiredVisible(c.colorEyedropperButton)
			&& c.hsvSquareSize > 0) {
			hsvSquareX = metrics.labelX + metrics.rowInset;
			hsvSquareY = cursor.takeColorRowY(c.colorSwatchSize, metrics.gap, compactAdvancedPanelRows(metrics, c) ? 10 : 14);
		}
		if (widget == c.presetCaptionWidget || widget == c.iconTypeCaptionWidget || widget == c.blockIconCaptionWidget) {
			layoutDetailsCaption(widget, metrics, cursor, c);
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if (widget == c.labelIconValueButton && visibleBlockOrCustomIconDropdown(c)) {
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if (widget == c.labelCustomizeButton) {
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if (widget == c.managePresetsButton && c.labelPresetDropdown != null && isDesiredVisible(c, c.labelPresetDropdown)) {
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if (widget == c.labelHeaderWidget && c.labelToggleRow != null && isDesiredVisible(c, c.labelToggleRow)) {
			int width = metrics.labelHeaderWidth();
			widget.setX(metrics.labelX);
			widget.setWidth(width);
			c.labelToggleRow.setX(metrics.headerToggleX(metrics.labelX, width));
			c.labelToggleRow.setWidth(metrics.headerToggleWidth());
			int y = cursor.takeLabelY(widget.getHeight(), metrics.gap);
			c.detailsScrollState.putBaseY(c.labelHeaderWidget, y);
			c.detailsScrollState.putBaseY(c.labelToggleRow, y);
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if (widget == c.blockHeaderWidget && c.blockToggleRow != null && isDesiredVisible(c, c.blockToggleRow)) {
			widget.setX(metrics.blockX);
			widget.setWidth(metrics.blockW);
			c.blockToggleRow.setX(metrics.headerToggleX(metrics.blockX, metrics.blockW));
			c.blockToggleRow.setWidth(metrics.headerToggleWidth());
			int y = cursor.takeBlockY(widget.getHeight(), metrics.gap);
			c.detailsScrollState.putBaseY(c.blockHeaderWidget, y);
			c.detailsScrollState.putBaseY(c.blockToggleRow, y);
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if (widget == c.labelPresetDropdown && c.managePresetsButton != null && isDesiredVisible(c, c.managePresetsButton)) {
			layoutDropdownWithButton(widget, c.managePresetsButton, metrics, cursor, 0, metrics.labelActionButtonW, c);
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if ((widget == c.blockIconDropdown || widget == c.customIconDropdown)
			&& c.labelIconValueButton != null
			&& isDesiredVisible(c, c.labelIconValueButton)) {
			layoutDropdownWithButton(widget, c.labelIconValueButton, metrics, cursor, metrics.blockPreviewW + metrics.rowGap, metrics.blockBrowseButtonW, c);
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if (widget == c.initialIconPreviewAnchor) {
			widget.setX(metrics.initialIconPreviewX());
			widget.setWidth(metrics.commonDropdownW);
			c.detailsScrollState.putBaseY(widget, cursor.takeLabelY(widget.getHeight(), metrics.gap));
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		if (widget == c.labelIconTypeDropdown) {
			widget.setX(metrics.primaryDropdownX());
			widget.setWidth(metrics.commonDropdownW);
			c.detailsScrollState.putBaseY(widget, cursor.takeLabelY(widget.getHeight(), metrics.gap));
			return new SpecialResult(true, hsvSquareX, hsvSquareY);
		}
		return new SpecialResult(false, hsvSquareX, hsvSquareY);
	}

	private static void layoutDetailsCaption(AbstractWidget widget, DetailsLayoutMetrics metrics, DetailsLayoutCursor cursor, Context c) {
		widget.setX(metrics.captionX());
		widget.setWidth(metrics.captionWidth());
		c.detailsScrollState.putBaseY(widget, cursor.takeLabelY(widget.getHeight(), compactAdvancedPanelRows(metrics, c) ? 3 : 5));
	}

	private static boolean visibleBlockOrCustomIconDropdown(Context c) {
		return (c.blockIconDropdown != null && isDesiredVisible(c, c.blockIconDropdown))
			|| (c.customIconDropdown != null && isDesiredVisible(c, c.customIconDropdown));
	}

	private static boolean isDesiredVisible(Context c, AbstractWidget widget) {
		return c.detailsScrollState.desiredVisible(widget);
	}

	private static void layoutDropdownWithButton(
		AbstractWidget dropdown,
		AbstractWidget button,
		DetailsLayoutMetrics metrics,
		DetailsLayoutCursor cursor,
		int leadingWidth,
		int buttonWidth,
		Context c
	) {
		int dropdownX = metrics.dropdownX(leadingWidth);
		dropdown.setX(dropdownX);
		dropdown.setWidth(metrics.commonDropdownW);
		button.setX(metrics.dropdownButtonX(leadingWidth));
		button.setWidth(buttonWidth);
		int y = cursor.takeLabelY(dropdown.getHeight(), metrics.gap);
		c.detailsScrollState.putBaseY(dropdown, y);
		c.detailsScrollState.putBaseY(button, y);
	}

	private static void layoutGenericDetailsWidget(AbstractWidget widget, DetailsLayoutMetrics metrics, DetailsLayoutCursor cursor, Context c, boolean pinAdvancedPanel) {
		DetailsColumn column = c.detailsScrollState.column(widget);
		if (column == DetailsColumn.BLOCK) {
			widget.setX(metrics.blockX);
			widget.setWidth(metrics.blockW);
			c.detailsScrollState.putBaseY(widget, cursor.takeBlockY(widget.getHeight(), metrics.gap));
			return;
		}
		if (column == DetailsColumn.FULL) {
			layoutFullWidthDetailsWidget(widget, metrics, cursor, c, pinAdvancedPanel);
			return;
		}
		widget.setX(metrics.labelX);
		widget.setWidth(metrics.labelW);
		c.detailsScrollState.putBaseY(widget, cursor.takeLabelY(widget.getHeight(), metrics.gap));
	}

	private static void layoutFullWidthDetailsWidget(AbstractWidget widget, DetailsLayoutMetrics metrics, DetailsLayoutCursor cursor, Context c, boolean pinAdvancedPanel) {
		int y = Math.max(cursor.blockY, cursor.labelY);
		int rowX = metrics.fullRowX();
		int rowW = metrics.fullRowWidth();
		widget.setX(rowX);
		widget.setWidth(rowW);
		if (widget == c.openClumpToggleButton) {
			y = metrics.advancedRowY(c.advancedPanelTop);
		} else if (widget == c.groupCollapseDistanceSlider) {
			setGroupCollapseDistanceEmbedded(c, true);
			y = metrics.advancedRowY(c.advancedPanelTop);
			int labelSpace = metrics.fullRowLabelSpace();
			widget.setX(rowX + labelSpace);
			widget.setWidth(metrics.fullRowControlWidthAfterLabel());
		} else if (widget == c.folderKeybindRow) {
			y = folderKeybindRowY(metrics, c);
		} else if (widget == c.lockedToggleRow) {
			y = lockedToggleRowY(metrics, c);
		}
		c.detailsScrollState.putBaseY(widget, y);
		if (pinAdvancedPanel && isAdvancedWidget(widget, c)) {
			return;
		}
		cursor.advanceBothFrom(y, widget.getHeight(), metrics.gap);
	}

	private static void applyPinnedAdvancedPositions(Context c) {
		applyPinnedAdvancedPosition(c, c.openClumpToggleButton);
		applyPinnedAdvancedPosition(c, c.groupCollapseDistanceSlider);
		applyPinnedAdvancedPosition(c, c.folderKeybindRow);
		applyPinnedAdvancedPosition(c, c.lockedToggleRow);
	}

	private static void applyPinnedAdvancedPosition(Context c, AbstractWidget widget) {
		if (widget == null) {
			return;
		}
		Integer base = c.detailsScrollState.baseY(widget);
		if (base == null) {
			return;
		}
		widget.setY(base);
		boolean inAdvancedViewport = base + widget.getHeight() >= c.advancedPanelTop && base <= c.detailsScrollBottom;
		WidgetVisibility.set(widget, c.detailsScrollState.desiredVisible(widget) && inAdvancedViewport);
		widget.active = c.detailsScrollState.desiredActive(widget) && inAdvancedViewport;
	}

	private static boolean isAdvancedWidget(AbstractWidget widget, Context c) {
		return widget == c.openClumpToggleButton || widget == c.groupCollapseDistanceSlider || widget == c.folderKeybindRow || widget == c.lockedToggleRow;
	}

	private static boolean compactAdvancedPanelRows(DetailsLayoutMetrics metrics, Context c) {
		return (c.largeLayout || c.mapEditorOnly) && !metrics.folderLikeColorEditor;
	}

	private static boolean largeInlineLabelEditor(Context c) {
		return (c.largeLayout || c.mapEditorOnly)
			&& !c.wideEditor
			&& c.managePresetsButton != null
			&& c.detailsScrollState.desiredVisible(c.managePresetsButton);
	}

	private static CompactAdvancedBounds compactAdvancedBounds(DetailsLayoutMetrics metrics, Context c, int contentBottom, double scroll) {
		int x = c.detailsScrollLeft;
		int fallbackRight = c.detailsScrollLeft + Math.max(0, c.detailsScrollWidth);
		int footerGap = Math.max(10, metrics.gap);
		int right = fallbackRight;
		int baseY = Math.max(c.detailsScrollTop, (int)Math.round(contentBottom - scroll));
		int footerBottom = c.footerActionTop > baseY ? c.footerActionTop - footerGap : c.detailsScrollBottom;
		int bottom = Math.max(c.detailsScrollBottom, footerBottom);
		int clearanceTop = Math.max(
			compactAdvancedOpenLabelClearanceTop(metrics, c, scroll),
			compactAdvancedNormalContentClearanceTop(metrics, c, scroll)
		);
		int desiredY = Math.max(baseY + compactAdvancedTopGap(metrics, c), clearanceTop);
		int minHeight = compactAdvancedMinHeight(metrics, c);
		int minHeightY = Math.max(c.detailsScrollTop, bottom - minHeight);
		int y = Math.min(desiredY, minHeightY);
		y = Math.max(y, clearanceTop);
		int width = Math.max(0, right - x);
		int height = Math.max(0, bottom - y);
		if (width <= 0 || height <= 0) {
			return CompactAdvancedBounds.EMPTY;
		}
		return new CompactAdvancedBounds(x, y, width, height);
	}

	private static int compactAdvancedTopGap(DetailsLayoutMetrics metrics, Context c) {
		if (c.groupAdvancedActive) {
			return Math.max(24, metrics.gap + 20);
		}
		return Math.max(40, metrics.gap + 34);
	}

	private static int compactAdvancedOpenLabelClearanceTop(DetailsLayoutMetrics metrics, Context c, double scroll) {
		if (c.groupAdvancedActive || c.labelCustomizeButton == null || !c.detailsScrollState.desiredVisible(c.labelCustomizeButton)) {
			return Integer.MIN_VALUE;
		}
		Integer baseY = c.detailsScrollState.baseY(c.labelCustomizeButton);
		if (baseY == null) {
			return Integer.MIN_VALUE;
		}
		int buttonBottom = (int)Math.round(baseY - scroll) + c.labelCustomizeButton.getHeight();
		return buttonBottom + compactAdvancedOpenLabelPadding(metrics);
	}

	private static int compactAdvancedOpenLabelPadding(DetailsLayoutMetrics metrics) {
		return Math.max(24, metrics.gap + 18);
	}

	private static int compactAdvancedNormalContentClearanceTop(DetailsLayoutMetrics metrics, Context c, double scroll) {
		int bottom = Integer.MIN_VALUE;
		for (AbstractWidget widget : c.detailsScrollState.widgets()) {
			if (widget == null || isAdvancedWidget(widget, c) || !c.detailsScrollState.desiredVisible(widget)) {
				continue;
			}
			Integer baseY = c.detailsScrollState.baseY(widget);
			if (baseY == null) {
				continue;
			}
			bottom = Math.max(bottom, (int)Math.round(baseY - scroll) + widget.getHeight());
		}
		bottom = Math.max(bottom, compactAdvancedOpacityRowsBottom(c, scroll));
		return bottom == Integer.MIN_VALUE ? Integer.MIN_VALUE : bottom + compactAdvancedContentPadding(metrics);
	}

	private static int compactAdvancedOpacityRowsBottom(Context c, double scroll) {
		if (c.throughWallsRow == null || !c.detailsScrollState.desiredVisible(c.throughWallsRow)) {
			return Integer.MIN_VALUE;
		}
		Integer baseY = c.detailsScrollState.baseY(c.throughWallsRow);
		if (baseY == null) {
			return Integer.MIN_VALUE;
		}
		int rowW = Math.max(0, c.throughWallsRow.getWidth());
		boolean tight = rowW < 260;
		int startY = (int)Math.round(baseY - scroll) + c.throughWallsRow.getHeight() + (tight ? 22 : 34);
		int rowSpacing = tight ? 44 : 54;
		return startY + rowSpacing + 36;
	}

	private static int compactAdvancedContentPadding(DetailsLayoutMetrics metrics) {
		return Math.max(10, metrics.gap + 8);
	}

	private static int compactAdvancedMinHeight(DetailsLayoutMetrics metrics, Context c) {
		if (compactAdvancedRowCount(c) <= 0) {
			return 42;
		}
		return 6 + 20 + compactAdvancedRowHeight(c) + Math.max(10, metrics.gap);
	}

	private static void layoutCompactAdvancedPanelRows(DetailsLayoutMetrics metrics, Context c, CompactAdvancedBounds bounds, double scroll) {
		int count = compactAdvancedRowCount(c);
		if (count <= 0 || bounds.isEmpty()) {
			setGroupCollapseDistanceEmbedded(c, true);
			return;
		}
		int rowH = compactAdvancedRowHeight(c);
		int rowY = compactAdvancedRowY(bounds, rowH);
		layoutOpenLabelEditorAboveCompactAdvanced(metrics, c, bounds, scroll);
		if (c.groupAdvancedActive && c.groupCollapseDistanceSlider != null) {
			layoutCompactGroupAdvancedRows(metrics, c, bounds, rowY);
			return;
		}
		int rowGap = Math.max(8, metrics.gap + 4);
		int rowX = bounds.x() + COMPACT_CARD_INSET;
		int rowRight = bounds.right() - COMPACT_CARD_INSET;
		int rowW = Math.max(60, (rowRight - rowX - rowGap * (count - 1)) / count);
		int x = rowX;
		x = layoutCompactAdvancedRow(c.openClumpToggleButton, c, x, rowW, rowY, rowGap);
		x = layoutCompactAdvancedRow(c.groupCollapseDistanceSlider, c, x, rowW, rowY, rowGap);
		x = layoutCompactAdvancedRow(c.folderKeybindRow, c, x, rowW, rowY, rowGap);
		layoutCompactAdvancedRow(c.lockedToggleRow, c, x, rowW, rowY, rowGap);
	}

	private static void layoutCompactGroupAdvancedRows(DetailsLayoutMetrics metrics, Context c, CompactAdvancedBounds bounds, int rowY) {
		int rowGap = Math.max(10, metrics.gap + 4);
		int rowX = bounds.x() + COMPACT_CARD_INSET;
		int rowRight = bounds.right() - COMPACT_CARD_INSET;
		int availableW = Math.max(0, rowRight - rowX);
		int lockedW = c.lockedAdvancedActive && c.lockedToggleRow != null ? Math.min(190, Math.max(170, availableW / 5)) : 0;
		int collapseRight = rowRight - (lockedW > 0 ? lockedW + rowGap : 0);
		int labelSpace = 150;
		if (availableW > 0) {
			labelSpace = Math.min(labelSpace, Math.max(120, availableW - lockedW - rowGap - 80));
		}
		setGroupCollapseDistanceEmbedded(c, true);
		c.groupCollapseDistanceSlider.setX(rowX + labelSpace);
		c.groupCollapseDistanceSlider.setWidth(Math.max(80, collapseRight - c.groupCollapseDistanceSlider.getX()));
		c.detailsScrollState.putBaseY(c.groupCollapseDistanceSlider, rowY);
		if (lockedW > 0) {
			c.lockedToggleRow.setX(rowRight - lockedW);
			c.lockedToggleRow.setWidth(lockedW);
			c.detailsScrollState.putBaseY(c.lockedToggleRow, rowY);
		}
	}

	private static void layoutOpenLabelEditorAboveCompactAdvanced(DetailsLayoutMetrics metrics, Context c, CompactAdvancedBounds bounds, double scroll) {
		if (c.groupAdvancedActive || c.labelCustomizeButton == null || !c.detailsScrollState.desiredVisible(c.labelCustomizeButton)) {
			return;
		}
		Integer baseY = c.detailsScrollState.baseY(c.labelCustomizeButton);
		if (baseY == null) {
			return;
		}
		int maxY = (int)Math.round(bounds.y() + scroll) - compactAdvancedOpenLabelPadding(metrics) - c.labelCustomizeButton.getHeight();
		if (baseY > maxY) {
			c.detailsScrollState.putBaseY(c.labelCustomizeButton, Math.max(c.detailsScrollTop, maxY));
		}
	}

	private static int compactAdvancedRowY(CompactAdvancedBounds bounds, int rowH) {
		int panelH = bounds.height();
		if (panelH <= rowH + 8) {
			return bounds.y() + Math.max(0, (panelH - rowH) / 2);
		}
		int rowY = bounds.y() + Math.min(30, Math.max(18, (panelH - rowH) / 2 + 12));
		return Math.max(bounds.y() + 12, Math.min(rowY, bounds.bottom() - 6 - rowH));
	}

	private static int compactAdvancedRowCount(Context c) {
		int count = 0;
		for (AbstractWidget widget : new AbstractWidget[] { c.openClumpToggleButton, c.groupCollapseDistanceSlider, c.lockedToggleRow }) {
			if (widget != null && compactAdvancedWidgetVisible(c, widget)) {
				count++;
			}
		}
		return count;
	}

	private static int compactAdvancedRowHeight(Context c) {
		int rowH = 20;
		for (AbstractWidget widget : new AbstractWidget[] { c.openClumpToggleButton, c.groupCollapseDistanceSlider, c.lockedToggleRow }) {
			if (widget != null && compactAdvancedWidgetVisible(c, widget)) {
				rowH = Math.max(rowH, widget.getHeight());
			}
		}
		return rowH;
	}

	private static int layoutCompactAdvancedRow(AbstractWidget widget, Context c, int x, int rowW, int y, int rowGap) {
		if (widget == null || !compactAdvancedWidgetVisible(c, widget)) {
			return x;
		}
		if (widget == c.groupCollapseDistanceSlider) {
			setGroupCollapseDistanceEmbedded(c, false);
		}
		widget.setX(x);
		widget.setWidth(rowW);
		c.detailsScrollState.putBaseY(widget, y);
		return x + rowW + rowGap;
	}

	private static void applyCompactAdvancedPositions(Context c, CompactAdvancedBounds bounds) {
		applyCompactAdvancedPosition(c, c.openClumpToggleButton, bounds);
		applyCompactAdvancedPosition(c, c.groupCollapseDistanceSlider, bounds);
		applyCompactAdvancedPosition(c, c.folderKeybindRow, bounds);
		applyCompactAdvancedPosition(c, c.lockedToggleRow, bounds);
	}

	private static void applyCompactAdvancedPosition(Context c, AbstractWidget widget, CompactAdvancedBounds bounds) {
		if (widget == null) {
			return;
		}
		if (bounds.isEmpty()) {
			WidgetVisibility.set(widget, false);
			widget.active = false;
			return;
		}
		Integer base = c.detailsScrollState.baseY(widget);
		if (base == null) {
			WidgetVisibility.set(widget, false);
			widget.active = false;
			return;
		}
		widget.setY(base);
		boolean inViewport = base + widget.getHeight() >= bounds.y() && base <= bounds.bottom();
		WidgetVisibility.set(widget, compactAdvancedWidgetVisible(c, widget) && inViewport);
		widget.active = compactAdvancedWidgetActive(c, widget) && inViewport;
	}

	private static boolean compactAdvancedWidgetVisible(Context c, AbstractWidget widget) {
		if (widget == c.openClumpToggleButton) {
			return c.clumpAdvancedActive;
		}
		if (widget == c.groupCollapseDistanceSlider) {
			return c.groupAdvancedActive;
		}
		if (widget == c.folderKeybindRow) {
			return false;
		}
		if (widget == c.lockedToggleRow) {
			return c.lockedAdvancedActive;
		}
		return isDesiredVisible(c, widget);
	}

	private static boolean compactAdvancedWidgetActive(Context c, AbstractWidget widget) {
		if (widget == c.openClumpToggleButton) {
			return c.clumpAdvancedActive && !c.advancedSelectionLocked;
		}
		if (widget == c.groupCollapseDistanceSlider) {
			return c.groupAdvancedActive && !c.advancedSelectionLocked;
		}
		if (widget == c.folderKeybindRow) {
			return false;
		}
		if (widget == c.lockedToggleRow) {
			return c.lockedAdvancedActive;
		}
		return c.detailsScrollState.desiredActive(widget);
	}

	private static void setGroupCollapseDistanceEmbedded(Context c, boolean embeddedRow) {
		if (c.groupCollapseDistanceSlider instanceof WaypointRangedFloatSlider slider) {
			slider.setEmbeddedRow(embeddedRow);
		}
	}

	private static int lockedToggleRowY(DetailsLayoutMetrics metrics, Context c) {
		if (c.folderEditor || c.commonBulkEditor) {
			int y = c.advancedPanelTop + 26;
			if (c.folderKeybindRow != null && isDesiredVisible(c, c.folderKeybindRow)) {
				y += c.folderKeybindRow.getHeight() + Math.max(6, metrics.gap);
			}
			return y;
		}
		int y = metrics.advancedRowY(c.advancedPanelTop);
		if (c.openClumpToggleButton != null && isDesiredVisible(c, c.openClumpToggleButton)) {
			y += c.openClumpToggleButton.getHeight() + Math.max(6, metrics.gap);
		}
		if (c.groupCollapseDistanceSlider != null && isDesiredVisible(c, c.groupCollapseDistanceSlider)) {
			y += c.groupCollapseDistanceSlider.getHeight() + Math.max(6, metrics.gap);
		}
		return y;
	}

	private static int folderKeybindRowY(DetailsLayoutMetrics metrics, Context c) {
		return c.advancedPanelTop + 26;
	}

	static final class Context {
		DetailsScrollState detailsScrollState;
		int detailsScrollLeft;
		int detailsScrollWidth;
		int detailsScrollTop;
		int detailsScrollBottom;
		int settingsRowGap;
		int detailsLeft;
		int detailsTop;
		int propertiesPanelTop;
		int advancedPanelTop;
		int footerActionLeft;
		int footerActionTop;
		int hsvSquareX;
		int hsvSquareY;
		int hsvSquareSize;
		int colorSwatchSize;
		int detailsScrollContentHeight;
		double detailsScroll;
		boolean wideEditor;
		boolean commonBulkEditor;
		boolean folderEditor;
		boolean largeLayout;
		boolean mapEditorOnly;
		boolean lockedAdvancedActive;
		boolean clumpAdvancedActive;
		boolean groupAdvancedActive;
		boolean advancedSelectionLocked;
		AbstractWidget nameField;
		AbstractWidget colorEyedropperButton;
		AbstractWidget managePresetsButton;
		AbstractWidget labelPresetDropdown;
		AbstractWidget labelToggleRow;
		AbstractWidget labelHeaderWidget;
		AbstractWidget blockToggleRow;
		AbstractWidget blockHeaderWidget;
		AbstractWidget settingsGroupSpacer;
		AbstractWidget groupCollapseDistanceSlider;
		AbstractWidget openClumpToggleButton;
		AbstractWidget deleteOnArrivalToggleButton;
		AbstractWidget propertiesHeaderWidget;
		AbstractWidget throughWallsRow;
		AbstractWidget colorCaptionWidget;
		AbstractWidget presetCaptionWidget;
		AbstractWidget iconTypeCaptionWidget;
		AbstractWidget blockIconCaptionWidget;
		AbstractWidget labelIconValueButton;
		AbstractWidget labelCustomizeButton;
		AbstractWidget blockIconDropdown;
		AbstractWidget customIconDropdown;
		AbstractWidget initialIconPreviewAnchor;
		AbstractWidget labelIconTypeDropdown;
		AbstractWidget folderKeybindRow;
		AbstractWidget lockedToggleRow;
	}

	record Result(int hsvSquareX, int hsvSquareY, int detailsScrollContentHeight, double detailsScroll, CompactAdvancedBounds compactAdvancedBounds) {
	}

	record CompactAdvancedBounds(int x, int y, int width, int height) {
		static final CompactAdvancedBounds EMPTY = new CompactAdvancedBounds(0, 0, 0, 0);

		int right() {
			return this.x + this.width;
		}

		int bottom() {
			return this.y + this.height;
		}

		boolean isEmpty() {
			return this.width <= 0 || this.height <= 0;
		}
	}

	private record SpecialResult(boolean handled, int hsvSquareX, int hsvSquareY) {
	}
}







