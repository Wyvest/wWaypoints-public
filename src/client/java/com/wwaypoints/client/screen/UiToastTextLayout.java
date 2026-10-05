package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.FormattedCharSequence;

/** Paragraph gaps stay smaller than empty font lines, keeping list notices compact. */
record UiToastTextLayout(List<FormattedCharSequence> lines, List<Integer> offsets, int height) {
	private static final int LINE_GAP = 3;
	private static final int PARAGRAPH_GAP = 4;

	static UiToastTextLayout of(List<FormattedCharSequence> lines, int fontLineHeight) {
		List<Integer> offsets = new ArrayList<>(lines.size());
		int cursor = 0;
		boolean previousText = false;
		for (FormattedCharSequence line : lines) {
			boolean blank = line.accept((index, style, codePoint) -> Character.isWhitespace(codePoint));
			if (blank) {
				offsets.add(cursor);
				cursor += PARAGRAPH_GAP;
				previousText = false;
			} else {
				if (previousText) cursor += LINE_GAP;
				offsets.add(cursor);
				cursor += fontLineHeight;
				previousText = true;
			}
		}
		return new UiToastTextLayout(List.copyOf(lines), List.copyOf(offsets), cursor);
	}
}
