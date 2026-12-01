package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.function.Predicate;

final class SettingsNavigationRenderer {
	private SettingsNavigationRenderer() {
	}

	static void renderTabStrip(
		GuiGraphics guiGraphics,
		Font font,
		int mouseX,
		int mouseY,
		List<SettingsTabStripRow> rows,
		boolean primary,
		PillIndicator indicator,
		SettingsPillGroup pillPressGroup,
		int pillPressHoverIdx,
		Predicate<SettingsTabStripRow> activePredicate
	) {
		if (rows == null || rows.isEmpty()) {
			return;
		}
		SettingsTabStripRow first = rows.get(0);
		SettingsTabStripRow last = rows.get(rows.size() - 1);
		int stripLeft = first.x;
		int stripRight = last.x + last.w;
		int stripTop = first.y;
		int stripBot = first.y + first.h;
		UiPillStyle.renderContainer(guiGraphics, stripLeft, stripTop, stripRight, stripBot, primary);
		int pillPad = primary ? 3 : 2;
		SettingsPillGroup group = primary ? SettingsPillGroup.PRIMARY_TAB : SettingsPillGroup.SECONDARY_TAB;
		int targetIdx = -1;
		if (pillPressGroup == group && pillPressHoverIdx >= 0 && pillPressHoverIdx < rows.size()) {
			targetIdx = pillPressHoverIdx;
		} else {
			for (int i = 0; i < rows.size(); i++) {
				if (activePredicate.test(rows.get(i))) {
					targetIdx = i;
					break;
				}
			}
		}

		if (targetIdx >= 0) {
			SettingsTabStripRow tr = rows.get(targetIdx);
			indicator.setTarget(tr.x + pillPad, tr.y + pillPad, tr.x + tr.w - pillPad, tr.y + tr.h - pillPad);
		} else {
			indicator.reset();
		}

		boolean haveIndicator = targetIdx >= 0 && indicator.initialized;
		if (haveIndicator) {
			int ix0 = Math.round(indicator.x0);
			int iy0 = Math.round(indicator.y0);
			int ix1 = Math.round(indicator.x1);
			int iy1 = Math.round(indicator.y1);
			UiPillStyle.renderPill(guiGraphics, ix0, iy0, ix1, iy1, true, false);
		}

		boolean pressingThisGroup = pillPressGroup == group;
		for (int i = 0; i < rows.size(); i++) {
			SettingsTabStripRow row = rows.get(i);
			int px0 = row.x + pillPad;
			int py0 = row.y + pillPad;
			int px1 = row.x + row.w - pillPad;
			int py1 = row.y + row.h - pillPad;
			float tOverlap = haveIndicator
				? UiRenderUtil.overlapRatio(px0, py0, px1, py1, indicator.x0, indicator.y0, indicator.x1, indicator.y1)
				: 0.0F;
			boolean hovered = mouseX >= row.x && mouseX <= row.x + row.w && mouseY >= row.y && mouseY <= row.y + row.h;
			if (!pressingThisGroup && hovered && tOverlap < 0.1F) {
				UiPillStyle.renderPill(guiGraphics, px0, py0, px1, py1, false, true);
			}

			int labelColor = UiPillStyle.labelColor(tOverlap);
			int textW = font != null ? font.width(row.label) : 0;
			int textX = row.x + (row.w - textW) / 2;
			int textY = row.y + (row.h - 8) / 2;
			guiGraphics.drawString(font, Component.literal(row.label), textX, textY, labelColor, false);
		}
	}

	static void renderSidebarRows(
		GuiGraphics guiGraphics,
		Font font,
		List<SettingsSidebarRow> rows,
		PillIndicator sidebarIndicator,
		SettingsPillGroup pillPressGroup,
		boolean haveSidebarIndicator,
		int mouseX,
		int mouseY,
		java.util.function.Function<SettingsSidebarRow, String> labelFor,
		java.util.function.Function<SettingsSidebarRow, Identifier> iconFor,
		SettingsSidebarViewport viewport
	) {
		boolean pressingSidebar = pillPressGroup == SettingsPillGroup.SIDEBAR;
		String previousGroup = "";
		for (SettingsSidebarRow row : rows) {
			if (!previousGroup.equals(row.group)) {
				if (viewport.headingVisible(row)) guiGraphics.drawString(font, Component.literal(row.group), row.x + 12, row.y - 14, UiTheme.themedColor(0xFF969BA5, UiTheme.textMuted()), false);
				previousGroup = row.group;
			}
			if (!viewport.rowVisible(row)) continue;
			int pillX0 = row.x + 4;
			int pillX1 = row.x + row.w - 4;
			int pillY0 = row.y + 1;
			int pillY1 = row.y + row.h - 1;
			float tOverlap = haveSidebarIndicator
				? UiRenderUtil.overlapRatio(
					pillX0, pillY0, pillX1, pillY1, sidebarIndicator.x0, sidebarIndicator.y0, sidebarIndicator.x1, sidebarIndicator.y1
				)
				: 0.0F;
			boolean hovered = mouseX >= row.x && mouseX <= row.x + row.w && mouseY >= row.y && mouseY <= row.y + row.h;
			if (!pressingSidebar && hovered && tOverlap < 0.1F) {
				UiRenderUtil.fillRounded(guiGraphics, pillX0, pillY0, pillX1, pillY1, 536870911);
			}
			String label = labelFor.apply(row);
			int color = UiPillStyle.labelColor(tOverlap);
			Identifier navIcon = iconFor.apply(row);
			int labelX = row.x + 12;
			if (navIcon != null) {
				int iconY = row.y + (row.h - 16) / 2;
				int iconTint = UiRenderUtil.argbLerp(UiTheme.themedColor(0xFF8A93A0, UiTheme.textMuted()),
					UiTheme.themedColor(-11756801, UiTheme.accent()), tOverlap);
				com.wwaypoints.client.compat.GuiCompat.blit(guiGraphics, navIcon, labelX, iconY, 0.0F, 0.0F, 16, 16, 16, 16, iconTint);
				labelX += 22;
			}
			guiGraphics.drawString(font, Component.literal(label), labelX, row.y + (row.h - 8) / 2, color, false);
		}
	}
}







