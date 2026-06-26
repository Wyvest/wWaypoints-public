package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import java.util.ArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class SettingsTemplatesPage {
	private SettingsTemplatesPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = SettingsContentRows.addHeader(screen, startY, "Templates");
		screen.templates = new ArrayList<>(WaypointTemplates.all());
		if (screen.templatesSelectedIdx >= screen.templates.size()) {
			screen.templatesSelectedIdx = -1;
		}

		int listY = y + 4;
		int listH = Math.max(40, screen.contentBottom() - listY - (btnH + rowGap + 2));
		screen.templatesRowH = Math.max(18, btnH + 6);
		screen.templatesVisibleRows = Math.max(1, listH / screen.templatesRowH);
		screen.templatesScrollRow = UiListViewport.clampScrollRow(screen.templatesScrollRow, screen.templates.size(), screen.templatesVisibleRows);
		screen.templatesListX = screen.panelLeft();
		screen.templatesListY = listY;
		screen.templatesListW = screen.panelWidth();
		screen.templatesListH = listH;
		int btnY = screen.templatesListY + screen.templatesListH + rowGap;
		int btnW = 92;
		int btnGap = 6;
		UiButton rename = new UiButton(screen.panelLeft(), btnY, btnW, btnH, Component.literal("Rename"), () -> renameSelected(screen));
		screen.addSettingsWidget(rename);
		UiButton editGroup = new UiButton(
			screen.panelLeft() + btnW + btnGap, btnY, btnW, btnH, Component.literal("Edit"), () -> editSelectedGroup(screen)
		);
		screen.addSettingsWidget(editGroup);
		UiButton delete = new UiButton(
			screen.panelLeft() + (btnW + btnGap) * 2,
			btnY,
			btnW,
			btnH,
			Component.literal("Delete"),
			() -> deleteSelected(screen),
			true,
			UiButton.Style.DANGER
		);
		screen.addSettingsWidget(delete);
		boolean ok = screen.templatesSelectedIdx >= 0 && screen.templatesSelectedIdx < screen.templates.size();
		rename.active = ok;
		editGroup.active = ok;
		delete.active = ok;
	}

	static boolean isMouseOverList(SettingsScreen screen, double mouseX, double mouseY) {
		return screen.page == SettingsScreen.Page.TEMPLATES
			&& screen.templatesListW > 0
			&& screen.templatesListH > 0
			&& mouseX >= screen.templatesListX
			&& mouseX <= screen.templatesListX + screen.templatesListW
			&& mouseY >= screen.templatesListY
			&& mouseY <= screen.templatesListY + screen.templatesListH;
	}

	static int indexAt(SettingsScreen screen, double mouseX, double mouseY) {
		if (isMouseOverList(screen, mouseX, mouseY) && screen.templatesRowH > 0) {
			int row = (int)((mouseY - screen.templatesListY) / screen.templatesRowH);
			if (row >= 0 && row < screen.templatesVisibleRows) {
				int idx = screen.templatesScrollRow + row;
				return idx >= 0 && idx < screen.templates.size() ? idx : -1;
			}
			return -1;
		}
		return -1;
	}

	static boolean handlePageClick(SettingsScreen screen, MouseButtonEvent scaled, boolean doubleClick) {
		if (screen.page != SettingsScreen.Page.TEMPLATES) {
			return false;
		}
		if (screen.templatesContextMenuOpen && scaled.button() == 0) {
			if (handleContextMenuClick(screen, scaled.x(), scaled.y())) {
				return true;
			}
			if (!isMouseOverContextMenu(screen, scaled.x(), scaled.y())) {
				closeContextMenu(screen);
			}
		}
		if (scaled.button() == 1 && isMouseOverList(screen, scaled.x(), scaled.y())) {
			int idx = indexAt(screen, scaled.x(), scaled.y());
			if (idx >= 0) {
				screen.templatesSelectedIdx = idx;
				screen.init();
				openContextMenu(screen, (int)scaled.x(), (int)scaled.y());
			}
			return true;
		}
		if (scaled.button() == 0 && isMouseOverList(screen, scaled.x(), scaled.y())) {
			closeContextMenu(screen);
			int idx = indexAt(screen, scaled.x(), scaled.y());
			if (idx >= 0) {
				screen.templatesSelectedIdx = idx;
				if (doubleClick) {
					editSelectedGroup(screen);
					return true;
				}
				screen.templatesDragActive = true;
				screen.templatesDragMoved = false;
				screen.templatesDragStartIdx = idx;
				screen.templatesDragLastIdx = idx;
				screen.templatesDragStartY = scaled.y();
				screen.init();
				return true;
			}
			return true;
		}
		return false;
	}

	static boolean handleDrag(SettingsScreen screen, MouseButtonEvent scaled) {
		if (screen.page != SettingsScreen.Page.TEMPLATES
			|| scaled.button() != 0
			|| !screen.templatesDragActive
			|| screen.templatesSelectedIdx < 0
			|| screen.templatesSelectedIdx >= screen.templates.size()) {
			return false;
		}
		int idx = indexForDrag(screen, scaled.y());
		if (idx >= 0) {
			if (!screen.templatesDragMoved && Math.abs(scaled.y() - screen.templatesDragStartY) > 6.0) {
				screen.templatesDragMoved = true;
			}

			if (screen.templatesDragMoved && idx != screen.templatesDragLastIdx) {
				moveSelectedToIndex(screen, idx);
				screen.templatesDragLastIdx = idx;
				return true;
			}

			maybeAutoScrollForDrag(screen, scaled.y());
		}
		return false;
	}

	static void finishDrag(SettingsScreen screen) {
		screen.templatesDragActive = false;
		screen.templatesDragMoved = false;
	}

	static WaypointTemplates.Template selected(SettingsScreen screen) {
		return screen.templatesSelectedIdx >= 0 && screen.templatesSelectedIdx < screen.templates.size() ? screen.templates.get(screen.templatesSelectedIdx) : null;
	}

	static void applySelected(SettingsScreen screen) {
		WaypointTemplates.Template t = selected(screen);
		if (t != null) {
			if (WaypointsClient.applyTemplate(t)) {
				String name = t.name != null ? t.name : "Template";
				screen.showStatus(Component.literal("Template applied: " + name), ChatFormatting.GREEN);
			} else {
				screen.showStatus(Component.literal("Cannot apply template: waypoints in the way"), ChatFormatting.RED);
			}
		}
	}

	static void renameSelected(SettingsScreen screen) {
		WaypointTemplates.Template t = selected(screen);
		if (t != null && t.name != null) {
			screen.openChildScreen(new TemplateRenameScreen(screen, t.name, newName -> {
				if (newName != null && !newName.isBlank()) {
					WaypointTemplates.renameTemplate(t.name, newName);
				}
			}));
		}
	}

	static void editSelectedGroup(SettingsScreen screen) {
		WaypointTemplates.Template t = selected(screen);
		if (t != null && t.name != null) {
			screen.openChildScreen(new TemplateGroupSettingsScreen(screen, t.name, () -> screen.openChildScreen(screen)));
		}
	}

	static void deleteSelected(SettingsScreen screen) {
		WaypointTemplates.Template t = selected(screen);
		if (t != null && t.name != null) {
			screen.openChildScreen(new ConfirmScreen(confirmed -> {
				Minecraft mc = Minecraft.getInstance();
				if (confirmed) {
					WaypointTemplates.deleteTemplate(t.name);
					screen.templatesSelectedIdx = -1;
				}
				if (mc != null) {
					mc.setScreen(screen);
				}
			}, Component.literal("Delete template?"), Component.literal("This cannot be undone.")));
		}
	}

	static void openContextMenu(SettingsScreen screen, int x, int y) {
		closeContextMenu(screen);
		if (selected(screen) != null) {
			screen.templatesContextMenuOpen = true;
			screen.templatesContextMenuX = x;
			screen.templatesContextMenuY = y;
			screen.templatesContextMenuActions.clear();
			screen.templatesContextMenuActions.add(new TemplatesContextAction("Rename", false, () -> renameSelected(screen)));
			screen.templatesContextMenuActions.add(new TemplatesContextAction("Edit", false, () -> editSelectedGroup(screen)));
			screen.templatesContextMenuActions.add(new TemplatesContextAction("Delete", true, () -> deleteSelected(screen)));
		}
	}

	static void closeContextMenu(SettingsScreen screen) {
		screen.templatesContextMenuOpen = false;
		screen.templatesContextMenuActions.clear();
	}

	static int contextMenuWidth(SettingsScreen screen) {
		int width = 0;
		Font font = screen.screenFont();
		for (TemplatesContextAction a : screen.templatesContextMenuActions) {
			if (a != null) {
				width = Math.max(width, font.width(a.label));
			}
		}
		return Math.max(120, width + 16);
	}

	static int contextMenuHeight(SettingsScreen screen) {
		int pad = 4;
		int rowH = 18;
		return pad * 2 + screen.templatesContextMenuActions.size() * rowH;
	}

	static int contextMenuLeft(SettingsScreen screen) {
		int width = contextMenuWidth(screen);
		int minX = screen.templatesListX;
		int maxX = screen.templatesListX + screen.templatesListW - width;
		return UiRenderUtil.clampInt(screen.templatesContextMenuX, minX, Math.max(minX, maxX));
	}

	static int contextMenuTop(SettingsScreen screen) {
		int height = contextMenuHeight(screen);
		int bottom = screen.templatesListY + screen.templatesListH;
		int desiredTop = screen.templatesContextMenuY;
		if (desiredTop + height > bottom) {
			desiredTop = screen.templatesContextMenuY - height;
		}
		int minY = screen.templatesListY;
		int maxY = bottom - height;
		return UiRenderUtil.clampInt(desiredTop, minY, Math.max(minY, maxY));
	}

	static int indexForDrag(SettingsScreen screen, double mouseY) {
		if (screen.page == SettingsScreen.Page.TEMPLATES
			&& screen.templatesRowH > 0
			&& screen.templatesListW > 0
			&& screen.templatesListH > 0
			&& !screen.templates.isEmpty()) {
			int row = (int)((mouseY - screen.templatesListY) / screen.templatesRowH);
			row = Mth.clamp(row, 0, Math.max(0, screen.templatesVisibleRows - 1));
			int idx = screen.templatesScrollRow + row;
			return Mth.clamp(idx, 0, screen.templates.size() - 1);
		}
		return -1;
	}

	static void moveSelectedToIndex(SettingsScreen screen, int toIdx) {
		WaypointTemplates.Template t = selected(screen);
		if (t != null && t.name != null && !t.name.isBlank()) {
			int fromIdx = screen.templatesSelectedIdx;
			toIdx = Mth.clamp(toIdx, 0, screen.templates.size() - 1);
			if (fromIdx >= 0 && fromIdx < screen.templates.size() && fromIdx != toIdx) {
				WaypointTemplates.moveTemplateToIndex(t.name, toIdx);
				ArrayList<WaypointTemplates.Template> next = new ArrayList<>(screen.templates);
				WaypointTemplates.Template moved = next.remove(fromIdx);
				next.add(toIdx, moved);
				screen.templates = next;
				screen.templatesSelectedIdx = toIdx;
			}
		}
	}

	static void maybeAutoScrollForDrag(SettingsScreen screen, double mouseY) {
		if (!screen.templates.isEmpty() && screen.templatesVisibleRows > 0) {
			int maxRow = UiListViewport.maxScrollRow(screen.templates.size(), screen.templatesVisibleRows);
			int edge = 10;
			if (mouseY <= screen.templatesListY + edge && screen.templatesScrollRow > 0) {
				screen.templatesScrollRow = Math.max(0, screen.templatesScrollRow - 1);
			} else if (mouseY >= screen.templatesListY + screen.templatesListH - edge && screen.templatesScrollRow < maxRow) {
				screen.templatesScrollRow = Math.min(maxRow, screen.templatesScrollRow + 1);
			}
		}
	}

	static boolean isMouseOverContextMenu(SettingsScreen screen, double mouseX, double mouseY) {
		if (screen.templatesContextMenuOpen && !screen.templatesContextMenuActions.isEmpty()) {
			int menuX = contextMenuLeft(screen);
			int menuY = contextMenuTop(screen);
			int width = contextMenuWidth(screen);
			int height = contextMenuHeight(screen);
			return mouseX >= menuX && mouseX <= menuX + width && mouseY >= menuY && mouseY <= menuY + height;
		}
		return false;
	}

	static boolean handleContextMenuClick(SettingsScreen screen, double mouseX, double mouseY) {
		if (!screen.templatesContextMenuOpen || screen.templatesContextMenuActions.isEmpty()) {
			return false;
		} else if (!isMouseOverContextMenu(screen, mouseX, mouseY)) {
			return false;
		} else {
			int rowH = 18;
			int pad = 4;
			int idx = (int)((mouseY - contextMenuTop(screen) - pad) / rowH);
			if (idx >= 0 && idx < screen.templatesContextMenuActions.size()) {
				TemplatesContextAction action = screen.templatesContextMenuActions.get(idx);
				if (action != null && action.action != null) {
					action.action.run();
				}
				closeContextMenu(screen);
				return true;
			}
			return true;
		}
	}

	static void renderContextMenu(SettingsScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (screen.page == SettingsScreen.Page.TEMPLATES && screen.templatesContextMenuOpen && !screen.templatesContextMenuActions.isEmpty()) {
			int menuX = contextMenuLeft(screen);
			int menuY = contextMenuTop(screen);
			int width = contextMenuWidth(screen);
			int height = contextMenuHeight(screen);
			guiGraphics.fill(menuX, menuY, menuX + width, menuY + height, -535818224);
			guiGraphics.fill(menuX, menuY, menuX + width, menuY + 1, -11756801);
			guiGraphics.fill(menuX, menuY + height - 1, menuX + width, menuY + height, -11756801);
			int pad = 4;
			int rowH = 18;
			int rowY = menuY + pad;
			Font font = screen.screenFont();
			for (int i = 0; i < screen.templatesContextMenuActions.size(); i++) {
				TemplatesContextAction action = screen.templatesContextMenuActions.get(i);
				boolean hovered = mouseX >= menuX && mouseX <= menuX + width && mouseY >= rowY && mouseY <= rowY + rowH;
				if (hovered) {
					guiGraphics.fill(menuX + 1, rowY, menuX + width - 1, rowY + rowH, 709663487);
				}
				int color = action != null && action.destructive ? -2266261 : -1644826;
				String label = action != null ? action.label : "";
				guiGraphics.drawString(font, Component.literal(label), menuX + 8, rowY + 5, color, false);
				rowY += rowH;
			}
		}
	}

	static void renderList(SettingsScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (screen.templatesListW > 0 && screen.templatesListH > 0) {
			Font font = screen.screenFont();
			guiGraphics.fill(
				screen.templatesListX, screen.templatesListY, screen.templatesListX + screen.templatesListW, screen.templatesListY + screen.templatesListH, 537923600
			);
			guiGraphics.renderOutline(screen.templatesListX, screen.templatesListY, screen.templatesListW, screen.templatesListH, 822083583);
			if (screen.templates.isEmpty()) {
				guiGraphics.drawCenteredString(
					font,
					Component.literal("No templates yet"),
					screen.templatesListX + screen.templatesListW / 2,
					screen.templatesListY + screen.templatesListH / 2 - 4,
					-7364429
				);
			} else {
				int end = Math.min(screen.templates.size(), screen.templatesScrollRow + screen.templatesVisibleRows);
				for (int i = screen.templatesScrollRow; i < end; i++) {
					int rowY = screen.templatesListY + (i - screen.templatesScrollRow) * screen.templatesRowH;
					boolean hovered = isMouseOverList(screen, mouseX, mouseY) && mouseY >= rowY && mouseY <= rowY + screen.templatesRowH;
					boolean selected = i == screen.templatesSelectedIdx;
					int bg = selected ? 573789032 : (hovered ? 536870911 : 0);
					if (bg != 0) {
						guiGraphics.fill(screen.templatesListX + 1, rowY, screen.templatesListX + screen.templatesListW - 1, rowY + screen.templatesRowH, bg);
					}
					if (selected) {
						guiGraphics.fill(screen.templatesListX + 1, rowY, screen.templatesListX + 3, rowY + screen.templatesRowH, -11756801);
					}
					WaypointTemplates.Template t = screen.templates.get(i);
					if (t != null) {
						String iconId = t.group != null ? (t.group.iconId != null ? t.group.iconId : "minecraft:grass_block") : "minecraft:grass_block";
						int iconX = screen.templatesListX + 4;
						int iconY = rowY + Math.max(2, (screen.templatesRowH - 16) / 2);
						WaypointIcons.renderIcon(guiGraphics, iconId, iconX, iconY);
						int count = t.members != null ? t.members.size() : 0;
						String name = t.name != null ? t.name : "Template";
						String countText = count + " wp";
						int countW = font.width(countText);
						int textX = screen.templatesListX + 26;
						int textY = rowY + Math.max(2, (screen.templatesRowH - 8) / 2);
						int maxNameW = Math.max(0, screen.templatesListW - 6 - countW - (textX - screen.templatesListX) - 6);
						String drawName = name;
						if (font.width(name) > maxNameW && maxNameW > font.width("Ã¢â‚¬Â¦")) {
							drawName = font.plainSubstrByWidth(name, maxNameW - font.width("Ã¢â‚¬Â¦")) + "Ã¢â‚¬Â¦";
						}
						guiGraphics.drawString(font, Component.literal(drawName), textX, textY, -1381654, false);
						guiGraphics.drawString(
							font, Component.literal(countText), screen.templatesListX + screen.templatesListW - 6 - countW, textY, -7364429, false
						);
					}
				}
				if (screen.templates.size() > screen.templatesVisibleRows) {
					int trackX = screen.templatesListX + screen.templatesListW - 3;
					int trackY0 = screen.templatesListY + 1;
					int trackY1 = screen.templatesListY + screen.templatesListH - 1;
					int trackH = trackY1 - trackY0;
					UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackY0, trackH, screen.templatesVisibleRows, screen.templates.size(), screen.templatesScrollRow, 18);
					guiGraphics.fill(trackX, trackY0, trackX + 2, trackY1, 1073741823);
					if (thumb != null) {
						guiGraphics.fill(trackX, thumb.y(), trackX + 2, thumb.y() + thumb.height(), -1325400065);
					}
				}
			}
		}
	}
}







