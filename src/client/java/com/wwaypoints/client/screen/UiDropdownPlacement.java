package com.wwaypoints.client.screen;

record UiDropdownPlacement(int top, int rowHeight, int rows) {
	static final int CHROME = 6;
	private static final int EDGE = 2;
	private static final int GAP = 2;

	static UiDropdownPlacement fit(int fieldTop, int fieldBottom, int screenHeight, int rowHeight, int requestedRows) {
		int belowStart = fieldBottom + GAP;
		int aboveEnd = fieldTop - GAP;
		int below = screenHeight - EDGE - belowStart;
		int above = aboveEnd - EDGE;
		boolean opensAbove = below < requestedRows * rowHeight + CHROME && above > below;
		int available = opensAbove ? above : below;
		if (available <= CHROME) available = screenHeight - 2 * EDGE;
		int fittedHeight = Math.min(rowHeight, Math.max(1, available - CHROME));
		int rows = Math.min(requestedRows, Math.max(1, (available - CHROME) / fittedHeight));
		int height = CHROME + rows * fittedHeight;
		int top = opensAbove ? aboveEnd - height : belowStart;
		top = Math.max(EDGE, Math.min(top, screenHeight - EDGE - height));
		return new UiDropdownPlacement(top, fittedHeight, rows);
	}
}
