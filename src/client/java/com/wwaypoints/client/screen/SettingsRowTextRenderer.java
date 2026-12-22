package com.wwaypoints.client.screen;

import net.minecraft.ChatFormatting;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class SettingsRowTextRenderer {
	private static final int LABEL_DESCRIPTION_GAP = 3;
	static final int LABEL_OFFSET = 2;
	private SettingsRowTextRenderer() {
	}

	static int extraHeight(Font font, String description, int w, int rowH) {
		return extraHeight(font, description != null && !description.isBlank() ? Component.literal(description) : null, w, rowH);
	}

	static int extraHeight(Font font, Component description, int w, int rowH) {
		if (description != null && !description.getString().isBlank() && font != null) {
			int base = Math.max(1, rowH);
			int width = Math.max(1, w);
			int lineH = 9;
			int lineGap = 1;
			int padTop = 2;
			int needed = padTop + lineH + LABEL_DESCRIPTION_GAP;
			List<FormattedCharSequence> lines = font.split(description, width);
			int n = Math.max(1, lines.size());
			needed += n * lineH + Math.max(0, n - 1) * lineGap + 2;
			return Math.max(0, needed - base);
		}
		return 0;
	}

	static void renderWrapped(
		GuiGraphics guiGraphics,
		Font font,
		List<RowText> rows,
		double scroll,
		int viewportTop,
		int viewportBottom
	) {
		if (guiGraphics == null || font == null || rows == null || rows.isEmpty()) {
			return;
		}
		int lineH = 9;
		for (RowText row : rows) {
			int yy = (int)Math.round(row.y - scroll);
			int h = 14;
			int labelY = yy + LABEL_OFFSET;
			int descStartOff = labelY - yy + lineH + LABEL_DESCRIPTION_GAP;
			if (row.description != null && !row.description.isBlank()) {
				List<FormattedCharSequence> lines = font.split(Component.literal(row.description), Math.max(1, row.w));
				int n = Math.max(1, lines.size());
				h = Math.max(h, descStartOff + n * lineH + Math.max(0, n - 1) + 2);
			}
			if (yy + h >= viewportTop && yy <= viewportBottom) {
				renderWrappedRow(guiGraphics, font, row, yy, labelY, descStartOff);
			}
		}
	}

	private static void renderWrappedRow(
		GuiGraphics guiGraphics,
		Font font,
		RowText row,
		int yy,
		int labelY,
		int descStartOff
	) {
		int x = row.x;
		int w = row.w;
		boolean disabledRow = !row.enabled() || row.labelColor == UiTheme.TEXT_SUBTLE && row.labelColor != UiTheme.TEXT;
		Component labelComponent = fitLabel(font, row.labelComponent != null ? row.labelComponent
			: Component.literal(row.label != null ? row.label : ""), w);
		int labelColor = disabledRow ? UiTheme.TEXT_SUBTLE : row.labelColor;
		guiGraphics.drawString(font, labelComponent, x, labelY, labelColor, false);

		if (row.description != null && !row.description.isBlank()) {
			Component description = row.descriptionComponent != null ? row.descriptionComponent : Component.literal(row.description);
			List<FormattedCharSequence> lines = font.split(description, Math.max(1, w));
			int ty = yy + descStartOff;
			for (int i = 0; i < lines.size(); i++) {
				guiGraphics.drawString(font, lines.get(i), x, ty + i * 10, disabledRow ? 0xFF687486 : row.descColor, false);
			}
		}
	}

	static Component fitLabel(Font font, Component source, int width) {
		Component emphasized = source.copy().withStyle(ChatFormatting.BOLD);
		if (width <= 0 || font.width(emphasized) <= width) return emphasized;
		String plain = font.plainSubstrByWidth(source.getString(), Math.max(0, width));
		while (!plain.isEmpty()) {
			Component shortened = Component.literal(plain + "...").withStyle(ChatFormatting.BOLD);
			if (font.width(shortened) <= width) return shortened;
			plain = plain.substring(0, plain.length() - 1);
		}
		return Component.empty();
	}

}







