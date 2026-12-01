package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.compose.LabelComposition;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class SettingsComposerLayerListRenderer {
	private SettingsComposerLayerListRenderer() {
	}

	static void renderLayerList(
		GuiGraphics g,
		Font font,
		LabelComposition comp,
		int panelX,
		int panelY,
		int panelW,
		int composerRowH,
		int mouseX,
		int mouseY,
		List<String> kinds,
		Function<String, Identifier> layerIcon,
		Function<String, String> layerLabel,
		Predicate<String> selected,
		Predicate<String> visible,
		boolean layerDragActive,
		boolean layerDragMoved,
		String layerDragKind,
		double layerDragCurY,
		double layerDragAnchorOffY,
		boolean blockRenderAvailable,
		int blockRenderRowY,
		boolean blockRenderVisible,
		Identifier blockRenderIcon
	) {
		int baseY = panelY + 30;
		int layerRowH = Math.max(26, composerRowH + 6);
		int layerRowGap = 8;
		int stride = layerRowH + layerRowGap;
		int rowLeft = panelX + 2;
		int rowRight = panelX + panelW - 2;
		int handleX = panelX + 8;
		int handleW = 16;
		int checkSize = 14;
		int checkX = rowRight - checkSize - 8;
		int labelX = handleX + handleW + 6;
		int n = kinds.size();
		for (int disp = 0; disp < n; disp++) {
			String kind = kinds.get(n - 1 - disp);
			int y = baseY + disp * stride;
			renderLayerRow(
				g,
				font,
				layerIcon.apply(kind),
				layerLabel.apply(kind),
				selected.test(kind),
				mouseX >= rowLeft && mouseX <= rowRight && mouseY >= y - 2 && mouseY <= y + layerRowH + 2,
				layerDragActive && kind.equals(layerDragKind),
				visible.test(kind),
				y,
				layerRowH,
				rowLeft,
				rowRight,
				handleX,
				checkX,
				checkSize,
				labelX
			);
		}
		if (blockRenderAvailable) {
			renderBlockDisplayLayerRow(
				g,
				font,
				blockRenderIcon,
				mouseX >= rowLeft && mouseX <= rowRight && mouseY >= blockRenderRowY - 2 && mouseY <= blockRenderRowY + layerRowH + 2,
				blockRenderVisible,
				blockRenderRowY,
				layerRowH,
				rowLeft,
				rowRight,
				handleX,
				checkX,
				checkSize,
				labelX
			);
		}
		if (layerDragActive && layerDragMoved && layerDragKind != null && !layerDragKind.isEmpty()) {
			int gy = (int)Math.round(layerDragCurY - layerDragAnchorOffY);
			gy = Mth.clamp(gy, baseY - 8, baseY + n * stride);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, rowLeft, gy - 1, rowRight - rowLeft, layerRowH + 2, -11756801);
		}
	}

	static void renderLayerRow(
		GuiGraphics g,
		Font font,
		Identifier layerIcon,
		String label,
		boolean selected,
		boolean hovered,
		boolean dragging,
		boolean visible,
		int y,
		int layerRowH,
		int rowLeft,
		int rowRight,
		int handleX,
		int checkX,
		int checkSize,
		int labelX
	) {
		if (dragging) {
			g.fill(rowLeft, y - 2, rowRight, y + layerRowH + 2, 805306368);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, rowLeft, y - 2, rowRight - rowLeft, layerRowH + 4, 1615633151);
		} else if (selected) {
			g.fill(rowLeft, y - 2, rowRight, y + layerRowH + 2, 642554623);
			g.fill(rowLeft, y - 2, rowLeft + 2, y + layerRowH + 2, -11756801);
		} else if (hovered) {
			g.fill(rowLeft, y - 2, rowRight, y + layerRowH + 2, 352321535);
		}
		int labelColor = layerColor(visible, selected);
		if (layerIcon != null) {
			int iconY = y + (layerRowH - 16) / 2;
			com.wwaypoints.client.compat.GuiCompat.blit(g, layerIcon, handleX, iconY, 0.0F, 0.0F, 16, 16, 16, 16, labelColor);
		}
		g.drawString(font, Component.literal(label), labelX, y + (layerRowH - 9) / 2 + 1, labelColor, false);
		renderVisibilityCheckbox(g, checkX, y + (layerRowH - checkSize) / 2, checkSize, visible);
	}

	static void renderBlockDisplayLayerRow(
		GuiGraphics g,
		Font font,
		Identifier layerIcon,
		boolean hovered,
		boolean visible,
		int y,
		int layerRowH,
		int rowLeft,
		int rowRight,
		int handleX,
		int checkX,
		int checkSize,
		int labelX
	) {
		Component label = Component.literal("Block properties");
		int buttonX = rowLeft + 2;
		int buttonY = y;
		int iconW = layerIcon != null ? 16 + 6 : 0;
		int buttonW = Math.max(Math.max(0, rowRight - buttonX), 8 + iconW + font.width(label) + 8);
		int buttonH = layerRowH;
		if (buttonW <= 0 || buttonH <= 0) {
			return;
		}
		int bg = hovered ? 0x8A404040 : 0x70303030;
		int border = hovered ? 0x70FFFFFF : 0x45FFFFFF;
		g.fill(buttonX, buttonY, buttonX + buttonW, buttonY + buttonH, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, buttonX, buttonY, buttonW, buttonH, border);
		g.hLine(buttonX + 1, buttonX + buttonW - 2, buttonY + 1, 0x16FFFFFF);
		int textX = buttonX + 8;
		if (layerIcon != null) {
			int iconY = buttonY + (buttonH - 16) / 2;
			WaypointListRenderUtil.blitTintedScaledIcon(g, layerIcon, textX, iconY, 16, 16, 16, 0xFFFFFFFF);
			textX += 22;
		}
		int textY = buttonY + Math.max(0, (buttonH - font.lineHeight) / 2) + 1;
		g.drawString(font, label, textX, textY, 0xFFFFFFFF, false);
	}

	static int layerColor(boolean visible, boolean selected) {
		return visible
			? UiTheme.themedColor(selected ? 0xFFFFFFFF : 0xFFE0E0E0, UiTheme.text())
			: UiTheme.themedColor(0xFF666666, UiTheme.textMuted());
	}

	private static void renderVisibilityCheckbox(GuiGraphics g, int x, int y, int size, boolean visible) {
		g.fill(x, y, x + size, y + size, -15000805);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, size, size, visible ? -11756801 : -8947849);
		if (visible) {
			g.fill(x + 2, y + 2, x + size - 2, y + size - 2, -11756801);
		}
	}
}







