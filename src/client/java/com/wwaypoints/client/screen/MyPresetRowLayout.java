package com.wwaypoints.client.screen;

record MyPresetRowLayout(
	int rowX,
	int rowW,
	int dragX,
	int previewX,
	int previewSize,
	int nameX,
	int nameRight,
	int keybindX,
	int keybindW,
	int visibilityX,
	int visibilityW,
	int copyX,
	int copyW,
	int editX,
	int editW,
	int shareX,
	int shareW,
	int deleteX,
	int deleteW
) {
	boolean twoLine() { return nameRight > keybindX; }
	int actionHeight() { return keybindW > 0 ? visibilityW : 24; }
	int actionYOffset(int rowHeight) { return twoLine() ? 36 : (rowHeight - 4 - actionHeight()) / 2; }
	int nameYOffset(int rowHeight, int fontHeight) { return twoLine() ? 12 : (rowHeight - 4 - fontHeight) / 2; }
	int renameYOffset(int rowHeight, int fieldHeight) { return twoLine() ? 8 : (rowHeight - 4 - fieldHeight) / 2; }
	int nameHitTop() { return twoLine() ? 6 : 4; }
	int nameHitBottom(int rowHeight) { return twoLine() ? 30 : rowHeight - 8; }
	static MyPresetRowLayout forTemplates(int rowX, int rowW) {
		boolean compact = rowW < 560;
		int previewSize = compact ? 80 : 88;
		int previewX = rowX + 28;
		int nameX = previewX + previewSize + 12;
		int nameRight = rowX + rowW - 12;
		int deleteW = compact ? 24 : 80;
		int editW = compact ? 24 : 132;
		int shareW = compact ? 24 : 76;
		int deleteX = nameRight - deleteW;
		int editX = deleteX - 6 - editW;
		int shareX = editX - 6 - shareW;
		return new MyPresetRowLayout(rowX, rowW, rowX + 8, previewX, previewSize,
			nameX, shareX - 12, shareX, 0, shareX, 0, shareX, 0,
			editX, editW, shareX, shareW, deleteX, deleteW);
	}

	static MyPresetRowLayout forLibrary(int rowX, int rowW) {
		boolean twoLine = rowW < 480;
		int actionGap = 5;
		int deleteW = twoLine ? 20 : 22;
		int shareW = deleteW;
		int editW = deleteW;
		int copyW = deleteW;
		int visibilityW = deleteW;
		int keybindW = twoLine ? Math.max(86, Math.min(96, rowW / 5)) : Math.max(90, Math.min(110, rowW / 6));
		int actionRight = rowX + rowW - 12;
		int deleteX = actionRight - deleteW;
		int editX = deleteX - actionGap - editW;
		int shareX = editX - actionGap - shareW;
		int copyX = shareX - actionGap - copyW;
		int visibilityX = copyX - actionGap - visibilityW;
		int keybindX = visibilityX - actionGap - keybindW;
		int previewSize = twoLine ? 56 : 60;
		int previewX = rowX + 28;
		int dragX = rowX + 8;
		int nameX = previewX + previewSize + 12;
		int nameRight = twoLine ? actionRight : keybindX - 12;
		return new MyPresetRowLayout(
			rowX, rowW, dragX, previewX, previewSize, nameX, nameRight,
			keybindX, keybindW,
			visibilityX, visibilityW, copyX, copyW, editX, editW, shareX, shareW, deleteX, deleteW
		);
	}

    static MyPresetRowLayout forTemplatePicker(int rowX, int rowW, int actionSize, int actionGap, int useActionWidth) {
		int deleteW = actionSize;
		int shareW = actionSize;
		int editW = actionSize;
		int useW = useActionWidth;
		int actionRight = rowX + rowW - 14;
		int deleteX = actionRight - deleteW;
		int editX = deleteX - actionGap - editW;
		int shareX = editX - actionGap - shareW;
		int useX = shareX - actionGap - useW;
		int previewSize = 60;
		int previewX = rowX + 44;
		int dragX = rowX + 18;
		int nameX = previewX + previewSize + 16;
		int nameRight = useX - 18;
		return new MyPresetRowLayout(
			rowX, rowW, dragX, previewX, previewSize, nameX, nameRight,
			useX, useW,
			useX, 0, useX, 0, editX, editW, shareX, shareW, deleteX, deleteW
		);
	}

}
