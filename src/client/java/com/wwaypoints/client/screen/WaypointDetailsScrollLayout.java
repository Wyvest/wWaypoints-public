package com.wwaypoints.client.screen;

import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointDetailsScrollLayout {
	private WaypointDetailsScrollLayout() {
	}

	static Result layout(Context c) {
		if (c == null || c.detailsScrollState == null || c.detailsScrollState.isEmpty()) {
			return c != null ? new Result(c.hsvSquareX, c.hsvSquareY, c.detailsScrollContentHeight, c.detailsScroll) : new Result(0, 0, 0, 0.0);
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
		int hsvSquareX = c.hsvSquareX;
		int hsvSquareY = c.hsvSquareY;
		if (metrics.folderLikeColorEditor && c.colorEyedropperButton != null && c.detailsScrollState.desiredVisible(c.colorEyedropperButton)) {
			hsvSquareX = c.nameField != null ? c.nameField.getX() : c.detailsLeft + 10;
			hsvSquareY = c.nameField != null ? c.nameField.getY() + c.nameField.getHeight() + Math.max(10, metrics.gap + 4) : c.detailsTop + 42;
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
			if (metrics.folderLikeColorEditor && widget != c.lockedToggleRow) {
				if (widget == c.groupCollapseDistanceSlider || widget == c.openClumpToggleButton || widget == c.deleteOnArrivalToggleButton || widget == c.propertiesHeaderWidget) {
					continue;
				}
			}
			SpecialResult special = layoutSpecialDetailsWidget(widget, metrics, cursor, c, hsvSquareX, hsvSquareY);
			hsvSquareX = special.hsvSquareX();
			hsvSquareY = special.hsvSquareY();
			if (!special.handled()) {
				layoutGenericDetailsWidget(widget, metrics, cursor, c);
			}
		}
		if (c.labelCustomizeButton != null && c.detailsScrollState.desiredVisible(c.labelCustomizeButton)) {
			int presetDropdownY = c.labelPresetDropdown != null
				? c.detailsScrollState.baseYOr(c.labelPresetDropdown, c.detailsScrollTop + 30)
				: c.detailsScrollTop + 30;
			int editorY = metrics.labelCustomizeY(c.detailsScrollTop, presetDropdownY, c.propertiesPanelTop, c.labelCustomizeButton.getHeight());
			c.labelCustomizeButton.setX(metrics.labelCustomizeX());
			c.labelCustomizeButton.setWidth(metrics.labelCustomizeWidth());
			c.detailsScrollState.putBaseY(c.labelCustomizeButton, editorY);
			cursor.advanceAfterLabelCustomize(c.wideEditor, editorY, c.labelCustomizeButton.getHeight(), metrics.gap);
		}
		int yEnd = Math.max(cursor.blockY, cursor.labelY);
		int contentHeight = Math.max(0, yEnd - metrics.gap - c.detailsScrollTop);
		double scroll = WaypointListViewportModel.clampDetailsScroll(c.detailsScroll, contentHeight, c.detailsScrollTop, c.detailsScrollBottom);
		c.detailsScrollState.applyScrollPositions(scroll, c.detailsScrollTop, c.detailsScrollBottom);
		return new Result(hsvSquareX, hsvSquareY, contentHeight, scroll);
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
				hsvSquareX = metrics.labelX + 14;
				hsvSquareY = cursor.takeColorRowY(c.colorSwatchSize, metrics.gap);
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
			hsvSquareY = cursor.takeColorRowY(c.colorSwatchSize, metrics.gap);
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
		c.detailsScrollState.putBaseY(widget, cursor.takeLabelY(widget.getHeight(), 5));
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

	private static void layoutGenericDetailsWidget(AbstractWidget widget, DetailsLayoutMetrics metrics, DetailsLayoutCursor cursor, Context c) {
		DetailsColumn column = c.detailsScrollState.column(widget);
		if (column == DetailsColumn.BLOCK) {
			widget.setX(metrics.blockX);
			widget.setWidth(metrics.blockW);
			c.detailsScrollState.putBaseY(widget, cursor.takeBlockY(widget.getHeight(), metrics.gap));
			return;
		}
		if (column == DetailsColumn.FULL) {
			layoutFullWidthDetailsWidget(widget, metrics, cursor, c);
			return;
		}
		widget.setX(metrics.labelX);
		widget.setWidth(metrics.labelW);
		c.detailsScrollState.putBaseY(widget, cursor.takeLabelY(widget.getHeight(), metrics.gap));
	}

	private static void layoutFullWidthDetailsWidget(AbstractWidget widget, DetailsLayoutMetrics metrics, DetailsLayoutCursor cursor, Context c) {
		int y = Math.max(cursor.blockY, cursor.labelY);
		int rowX = metrics.fullRowX();
		int rowW = metrics.fullRowWidth();
		widget.setX(rowX);
		widget.setWidth(rowW);
		if (widget == c.openClumpToggleButton) {
			y = metrics.advancedRowY(c.advancedPanelTop);
		} else if (widget == c.groupCollapseDistanceSlider) {
			y = metrics.advancedRowY(c.advancedPanelTop);
			int labelSpace = metrics.fullRowLabelSpace();
			widget.setX(rowX + labelSpace);
			widget.setWidth(metrics.fullRowControlWidthAfterLabel());
		} else if (widget == c.lockedToggleRow) {
			y = lockedToggleRowY(metrics, c);
		}
		c.detailsScrollState.putBaseY(widget, y);
		cursor.advanceBothFrom(y, widget.getHeight(), metrics.gap);
	}

	private static int lockedToggleRowY(DetailsLayoutMetrics metrics, Context c) {
		int y = metrics.advancedRowY(c.advancedPanelTop);
		if (c.openClumpToggleButton != null && isDesiredVisible(c, c.openClumpToggleButton)) {
			y += c.openClumpToggleButton.getHeight() + Math.max(6, metrics.gap);
		}
		if (c.groupCollapseDistanceSlider != null && isDesiredVisible(c, c.groupCollapseDistanceSlider)) {
			y += c.groupCollapseDistanceSlider.getHeight() + Math.max(6, metrics.gap);
		}
		return y;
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
		int hsvSquareX;
		int hsvSquareY;
		int hsvSquareSize;
		int colorSwatchSize;
		int detailsScrollContentHeight;
		double detailsScroll;
		boolean wideEditor;
		boolean commonBulkEditor;
		boolean folderEditor;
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
		AbstractWidget lockedToggleRow;
	}

	record Result(int hsvSquareX, int hsvSquareY, int detailsScrollContentHeight, double detailsScroll) {
	}

	private record SpecialResult(boolean handled, int hsvSquareX, int hsvSquareY) {
	}
}







