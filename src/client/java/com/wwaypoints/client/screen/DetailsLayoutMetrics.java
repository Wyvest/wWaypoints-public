package com.wwaypoints.client.screen;

final class DetailsLayoutMetrics {
	final int labelX;
	final int detailsWidth;
	final int labelW;
	final int blockX;
	final int blockW;
	final int gap;
	final int rowInset;
	final int rowGap;
	final int labelActionButtonW;
	final int blockBrowseButtonW;
	final int blockPreviewW;
	final int commonDropdownW;
	final boolean wideEditor;
	final boolean commonBulkEditor;
	final boolean folderLikeColorEditor;

	static DetailsLayoutMetrics from(
		int detailsScrollLeft,
		int detailsScrollWidth,
		int settingsRowGap,
		int labelIconValueButtonHeight,
		boolean wideEditor,
		boolean commonBulkEditor,
		boolean folderEditor
	) {
		int colGap = 10;
		int labelX = detailsScrollLeft;
		int labelW = Math.max(120, (detailsScrollWidth - colGap) / 2);
		int blockX = labelX + labelW + colGap;
		int blockW = Math.max(120, detailsScrollWidth - labelW - colGap);
		int gap = Math.max(0, settingsRowGap);
		int rowInset = 10;
		int rowInnerW = Math.max(0, labelW - rowInset * 2);
		boolean narrowColumn = rowInnerW < 200;
		int rowGap = narrowColumn ? Math.max(6, Math.min(10, gap + 4)) : Math.max(12, gap + 4);
		int labelActionButtonW = narrowColumn
			? Math.max(68, Math.min(96, Math.max(1, rowInnerW / 2)))
			: Math.min(132, Math.max(112, labelW / 4 + 8));
		int blockBrowseButtonW = narrowColumn
			? Math.max(50, Math.min(70, Math.max(1, rowInnerW / 3)))
			: Math.min(92, Math.max(70, labelW / 4));
		int blockPreviewW = Math.max(18, Math.min(28, labelIconValueButtonHeight));
		int rowRightPad = narrowColumn ? 8 : 14;
		int minDropdownW = narrowColumn ? 48 : 80;
		int commonDropdownW = Math.max(minDropdownW, Math.min(
			rowInnerW,
			Math.min(
				labelW - rowInset - labelActionButtonW - rowGap - rowRightPad,
				labelW - rowInset - blockPreviewW - rowGap * 2 - blockBrowseButtonW - rowRightPad
			)
		));
		boolean folderLikeColorEditor = folderEditor || commonBulkEditor;
		return new DetailsLayoutMetrics(
			labelX, detailsScrollWidth, labelW, blockX, blockW, gap, rowInset, rowGap,
			labelActionButtonW, blockBrowseButtonW, blockPreviewW, commonDropdownW,
			wideEditor, commonBulkEditor, folderLikeColorEditor
		);
	}

	int captionX() {
		return this.labelX + this.rowInset;
	}

	int captionWidth() {
		return Math.max(0, this.labelW - this.rowInset * 2);
	}

	int dropdownX(int leadingWidth) {
		return this.labelX + this.rowInset + leadingWidth;
	}

	int primaryDropdownX() {
		return dropdownX(0);
	}

	int dropdownButtonX(int leadingWidth) {
		return dropdownX(leadingWidth) + this.commonDropdownW + this.rowGap;
	}

	int initialIconPreviewX() {
		return dropdownX(this.blockPreviewW + this.rowGap);
	}

	int fullRowX() {
		return this.labelX + 10;
	}

	int fullRowWidth() {
		return Math.max(0, this.detailsWidth - 20);
	}

	int fullRowLabelSpace() {
		return Math.min(260, Math.max(160, fullRowWidth() / 3));
	}

	int labelHeaderWidth() {
		return this.wideEditor ? this.detailsWidth : this.labelW;
	}

	int headerToggleX(int headerX, int headerWidth) {
		return headerX + headerWidth - 49;
	}

	int headerToggleWidth() {
		return 44;
	}

	int advancedRowY(int advancedPanelTop) {
		return advancedPanelTop + 34;
	}

	int fullRowControlWidthAfterLabel() {
		return Math.max(120, fullRowWidth() - fullRowLabelSpace());
	}

	int labelCustomizeX() {
		return (this.wideEditor ? this.blockX : this.labelX) + this.rowInset;
	}

	int labelCustomizeWidth() {
		int columnWidth = this.wideEditor ? this.blockW : this.labelW;
		return Math.max(140, columnWidth - this.rowInset * 2);
	}

	int labelCustomizeY(int detailsScrollTop, int presetDropdownY, int propertiesPanelTop, int buttonHeight) {
		if (this.wideEditor) {
			return presetDropdownY;
		}
		return Math.max(detailsScrollTop + 24, propertiesPanelTop - buttonHeight - 24);
	}

	DetailsLayoutMetrics(
		int labelX,
		int detailsWidth,
		int labelW,
		int blockX,
		int blockW,
		int gap,
		int rowInset,
		int rowGap,
		int labelActionButtonW,
		int blockBrowseButtonW,
		int blockPreviewW,
		int commonDropdownW,
		boolean wideEditor,
		boolean commonBulkEditor,
		boolean folderLikeColorEditor
	) {
		this.labelX = labelX;
		this.detailsWidth = detailsWidth;
		this.labelW = labelW;
		this.blockX = blockX;
		this.blockW = blockW;
		this.gap = gap;
		this.rowInset = rowInset;
		this.rowGap = rowGap;
		this.labelActionButtonW = labelActionButtonW;
		this.blockBrowseButtonW = blockBrowseButtonW;
		this.blockPreviewW = blockPreviewW;
		this.commonDropdownW = commonDropdownW;
		this.wideEditor = wideEditor;
		this.commonBulkEditor = commonBulkEditor;
		this.folderLikeColorEditor = folderLikeColorEditor;
	}
}
