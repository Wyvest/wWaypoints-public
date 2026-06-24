package com.wwaypoints.render;

final class TextInkBounds {
	final int left;
	final int top;
	final int right;
	final int bottom;

	TextInkBounds(int left, int top, int right, int bottom) {
		this.left = left;
		this.top = top;
		this.right = Math.max(left + 1, right);
		this.bottom = Math.max(top + 1, bottom);
	}

	int width() {
		return Math.max(1, this.right - this.left);
	}

	int height() {
		return Math.max(1, this.bottom - this.top);
	}
}
