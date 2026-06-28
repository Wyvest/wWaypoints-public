package com.wwaypoints.client.screen;

final class DetailsLayoutCursor {
	int labelY;
	int blockY;
	boolean colorRowPlaced;

	static DetailsLayoutCursor startAt(int y) {
		return new DetailsLayoutCursor(y, y, false);
	}

	int takeLabelY(int height, int gap) {
		int y = this.labelY;
		this.labelY += height + gap;
		return y;
	}

	int takeBlockY(int height, int gap) {
		int y = this.blockY;
		this.blockY += height + gap;
		return y;
	}

	void advanceBothFrom(int y, int height, int gap) {
		this.blockY = y + height + gap;
		this.labelY = this.blockY;
	}

	int takeColorRowY(int height, int gap) {
		return takeColorRowY(height, gap, 14);
	}

	int takeColorRowY(int height, int gap, int minAfterGap) {
		int y = this.labelY;
		this.labelY += height + Math.max(minAfterGap, gap + 2);
		this.colorRowPlaced = true;
		return y;
	}

	void advanceAfterLabelCustomize(boolean wideEditor, int y, int height, int gap) {
		int nextY = y + height + gap;
		if (wideEditor) {
			this.blockY = Math.max(this.blockY, nextY);
		} else {
			this.labelY = Math.max(this.labelY, nextY);
		}
	}

	DetailsLayoutCursor(int labelY, int blockY, boolean colorRowPlaced) {
		this.labelY = labelY;
		this.blockY = blockY;
		this.colorRowPlaced = colorRowPlaced;
	}
}
