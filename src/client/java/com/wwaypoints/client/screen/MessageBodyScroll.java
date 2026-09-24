package com.wwaypoints.client.screen;

/**
 * Scroll position for a block of wrapped text.
 *
 * Pure arithmetic, kept out of the screen so the clamping is testable without a
 * running game. Offsets are in lines rather than pixels: text scrolls a whole
 * line at a time, which avoids half-rendered rows and makes the bounds obvious.
 */
final class MessageBodyScroll {
	private int total;
	private int visible;
	private int offset;

	/** Re-measure after a resize. The offset is kept but re-clamped. */
	void measure(int totalLines, int visibleLines) {
		total = Math.max(0, totalLines);
		visible = Math.max(1, visibleLines);
		offset = clamp(offset);
	}

	int offset() { return offset; }

	int visible() { return visible; }

	int total() { return total; }

	/** Lines that cannot be shown at once. Zero means no scrolling is possible. */
	int overflow() { return Math.max(0, total - visible); }

	boolean scrollable() { return overflow() > 0; }

	/**
	 * lines is positive to move towards the start of the text, matching the sign
	 * of a mouse wheel's vertical delta.
	 */
	boolean scrollBy(double lines) {
		if (!scrollable()) return false;
		int next = clamp(offset - (int) Math.signum(lines) * Math.max(1, (int) Math.abs(lines)));
		if (next == offset) return false;
		offset = next;
		return true;
	}

	/**
	 * Move to a pixel offset, used when the thumb is dragged. Rounded to whole
	 * lines so a drag lands on the same positions the wheel produces rather than
	 * leaving a row clipped.
	 */
	void offsetFromPixels(double pixels, int lineHeight) {
		if (lineHeight <= 0) return;
		offset = clamp((int) Math.round(pixels / lineHeight));
	}

	/** Content height in pixels, for the shared scrollbar arithmetic. */
	int contentPixels(int lineHeight) { return total * lineHeight; }

	/** Viewport height in pixels, for the shared scrollbar arithmetic. */
	int viewportPixels(int lineHeight) { return visible * lineHeight; }

	int offsetPixels(int lineHeight) { return offset * lineHeight; }

	/** Fraction of the way down, 0 to 1, for drawing a thumb. */
	float progress() {
		int overflow = overflow();
		return overflow == 0 ? 0f : (float) offset / overflow;
	}

	private int clamp(int value) {
		return Math.max(0, Math.min(value, overflow()));
	}
}
