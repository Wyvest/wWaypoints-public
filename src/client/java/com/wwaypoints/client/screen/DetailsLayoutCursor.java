package com.wwaypoints.client.screen;

final class DetailsLayoutCursor {
	int labelY;
	int blockY;
	boolean colorRowPlaced;

	static DetailsLayoutCursor startAt(int y) {
		return new DetailsLayoutCursor(y, y, false);
	}

	DetailsLayoutCursor(int labelY, int blockY, boolean colorRowPlaced) {
		this.labelY = labelY;
		this.blockY = blockY;
		this.colorRowPlaced = colorRowPlaced;
	}
}
