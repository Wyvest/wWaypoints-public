package com.wwaypoints.client.screen;

/** Keeps roster paging, compact rows and the footer in separate bounds. */
record PartyPeopleLayout(int rowTop, int rowHeight, int capacity, int page, int from, int to) {
	static int rowHeight(int width) {
		return width < 350 ? 62 : 38;
	}

	static int preferredHeight(int width, int members, boolean owned) {
		return (owned ? 198 : 154) + (1 + Math.max(1, Math.min(4, members))) * (rowHeight(width) + 4);
	}

	static PartyPeopleLayout create(int width, int height, int members, boolean owned, int requestedPage) {
		int top = owned ? 132 : 88;
		int rowHeight = rowHeight(width);
		int capacity = Math.max(1, (height - 66 - top - rowHeight - 4) / (rowHeight + 4));
		int page = Math.max(0, Math.min(requestedPage, Math.max(0, (members - 1) / capacity)));
		int from = Math.min(members, page * capacity);
		return new PartyPeopleLayout(top, rowHeight, capacity, page, from, Math.min(members, from + capacity));
	}

	int memberY(int index) {
		return rowTop + (index - from + 1) * (rowHeight + 4);
	}
}
