package com.wwaypoints.client.screen;

final class DetailsLayoutMetrics {
	final int labelX;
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

	DetailsLayoutMetrics(
		int labelX,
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
