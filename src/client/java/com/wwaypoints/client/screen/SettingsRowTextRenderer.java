package com.wwaypoints.client.screen;

import net.minecraft.ChatFormatting;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

final class SettingsRowTextRenderer {
	private static final int LABEL_DESCRIPTION_GAP = 3;
	private SettingsRowTextRenderer() {
	}

	static int extraHeight(Font font, String meta, String description, int w, int rowH) {
		return extraHeight(font, meta, description != null && !description.isBlank() ? Component.literal(description) : null, w, rowH);
	}

	static int searchCardVerticalPadding() {
		return 18;
	}

	static int searchCardTopInset() {
		return searchCardVerticalPadding() / 2;
	}

	static int extraHeight(Font font, String meta, Component description, int w, int rowH) {
		if ((description != null && !description.getString().isBlank() || meta != null && !meta.isBlank()) && font != null) {
			int base = Math.max(1, rowH);
			int width = Math.max(1, w);
			int lineH = 9;
			int lineGap = 1;
			int padTop = 2;
			int needed = padTop + lineH + LABEL_DESCRIPTION_GAP;
			if (meta != null && !meta.isBlank()) {
				List<FormattedCharSequence> metaLines = font.split(Component.literal(meta), width);
				int metaCount = Math.max(1, metaLines.size());
				needed += metaCount * lineH + Math.max(0, metaCount - 1) * lineGap + 3;
			}
			if (description != null && !description.getString().isBlank()) {
				List<FormattedCharSequence> lines = font.split(description, width);
				int n = Math.max(1, lines.size());
				needed += n * lineH + Math.max(0, n - 1) * lineGap + 2;
			}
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
		int viewportBottom,
		boolean searchFilterMode,
		int resultCardX,
		int resultCardW,
		Function<RowText, SettingsSearchJumpTarget> jumpTargetForRow
	) {
		if (guiGraphics == null || font == null || rows == null || rows.isEmpty()) {
			return;
		}
		int lineH = 9;
		for (RowText row : rows) {
			int yy = (int)Math.round(row.y - scroll);
			int h = 14;
			int cursorY = yy + 2;
			List<FormattedCharSequence> metaLines = List.of();
			if (row.meta != null && !row.meta.isBlank()) {
				metaLines = font.split(Component.literal(row.meta), Math.max(1, row.w));
				int metaCount = Math.max(1, metaLines.size());
				h = Math.max(h, 2 + metaCount * lineH + Math.max(0, metaCount - 1));
			}
			int labelY = yy + labelOffset(metaLines.size());
			if (!metaLines.isEmpty()) {
				h = Math.max(h, labelY - yy);
			}
			int descStartOff = labelY - yy + lineH + LABEL_DESCRIPTION_GAP;
			if (row.description != null && !row.description.isBlank()) {
				List<FormattedCharSequence> lines = font.split(Component.literal(row.description), Math.max(1, row.w));
				int n = Math.max(1, lines.size());
				h = Math.max(h, descStartOff + n * lineH + Math.max(0, n - 1) + 2);
			}
			if (yy + h >= viewportTop && yy <= viewportBottom) {
				renderWrappedRow(guiGraphics, font, row, yy, h, cursorY, labelY, descStartOff, metaLines, searchFilterMode, resultCardX, resultCardW, jumpTargetForRow);
			}
		}
	}

	private static void renderWrappedRow(
		GuiGraphics guiGraphics,
		Font font,
		RowText row,
		int yy,
		int h,
		int cursorY,
		int labelY,
		int descStartOff,
		List<FormattedCharSequence> metaLines,
		boolean searchFilterMode,
		int resultCardX,
		int resultCardW,
		Function<RowText, SettingsSearchJumpTarget> jumpTargetForRow
	) {
		int x = row.x;
		int w = row.w;
		boolean disabledRow = !row.enabled() || row.labelColor == UiTheme.textSubtle() && row.labelColor != UiTheme.text();
		if (searchFilterMode && row.boxHeight > 0) {
			int cardY = yy - searchCardTopInset();
			int cardH = Math.max(64, Math.max(row.boxHeight, h));
			UiRenderUtil.fillRounded(guiGraphics, resultCardX, cardY, resultCardX + resultCardW, cardY + cardH, UiTheme.themedColor(0x7621262D, UiTheme.controlBgStrong()));
			UiRenderUtil.outlineRounded(guiGraphics, resultCardX, cardY, resultCardX + resultCardW, cardY + cardH, UiTheme.themedColor(0x55A8B2C0, UiTheme.panelBorder()));
			Identifier icon = SettingsNavigationModel.sidebarIconForSearchMeta(row.meta);
			if (icon != null) {
				int iconSize = 32;
				int iconX = x;
				int iconY = cardY + Math.max(0, (cardH - iconSize) / 2);
				com.wwaypoints.client.compat.GuiCompat.blit(guiGraphics, icon, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, 16, 16, 16, 16, disabledRow ? 0xFF6F7C8A : 0xFFB8C6D8);
				x += 50;
				w = Math.max(1, w - 50);
			}
		}
		for (int i = 0; i < metaLines.size(); i++) {
			guiGraphics.drawString(font, metaLines.get(i), x, cursorY + i * 10, disabledRow ? UiTheme.textSubtle() : (searchFilterMode ? UiTheme.themedColor(0xFF4FA4FF, UiTheme.accent()) : -4208688), false);
		}
		Component labelComponent = fitLabel(font, row.labelComponent != null ? row.labelComponent
			: Component.literal(row.label != null ? row.label : ""), w);
		SettingsSearchJumpTarget jumpTarget = searchFilterMode && jumpTargetForRow != null ? jumpTargetForRow.apply(row) : null;
		int labelColor = disabledRow ? UiTheme.textSubtle() : (searchFilterMode && row.boxHeight > 0 ? UiTheme.themedColor(0xFFFFFFFF, UiTheme.text()) : (jumpTarget != null ? -1381654 : row.labelColor));
		guiGraphics.drawString(font, labelComponent, x, labelY, labelColor, false);

		if (row.description != null && !row.description.isBlank()) {
			Component description = row.descriptionComponent != null ? row.descriptionComponent : Component.literal(row.description);
			List<FormattedCharSequence> lines = font.split(description, Math.max(1, w));
			int ty = yy + descStartOff;
			for (int i = 0; i < lines.size(); i++) {
				guiGraphics.drawString(font, lines.get(i), x, ty + i * 10, disabledRow ? 0xFF687486 : (searchFilterMode && row.boxHeight > 0 ? UiTheme.themedColor(0xFFB8C0CC, UiTheme.textMuted()) : row.descColor), false);
			}
		}
	}

    static int labelOffset(int metaLines) {
        return 2 + (metaLines > 0 ? metaLines * 9 + Math.max(0, metaLines - 1) + 3 : 0);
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







