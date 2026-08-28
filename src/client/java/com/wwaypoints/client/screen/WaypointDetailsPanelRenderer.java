package com.wwaypoints.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

final class WaypointDetailsPanelRenderer {
	private WaypointDetailsPanelRenderer() {
	}

	static void renderEditCardChrome(
		GuiGraphics guiGraphics,
		Font font,
		EditBox nameField,
		EditBox xField,
		EditBox yField,
		EditBox zField,
		AbstractWidget copyCoordsButton,
		int detailsLeft,
		int detailsTop,
		int detailsWidth,
		int detailsScrollLeft,
		int detailsScrollTop,
		int detailsScrollBottom,
		int detailsScrollWidth,
		int propertiesPanelTop,
		int advancedPanelTop,
		int folderNamePanelBottom,
		boolean folderEditor,
		boolean commonBulkEditor,
		boolean wideEditor,
		boolean compactAdvancedPanel,
		int compactAdvancedX,
		int compactAdvancedY,
		int compactAdvancedWidth,
		int compactAdvancedHeight,
		AbstractWidget lockedToggleRow,
		AbstractWidget openClumpToggleButton,
		AbstractWidget groupCollapseDistanceSlider
	) {
		int cardPad = 10;
		if (nameField != null && nameField.visible) {
			int top = Math.max(detailsTop + 20, nameField.getY() - font.lineHeight - 10);
			int bottom = topFieldsBottom(nameField, xField, yField, zField, copyCoordsButton) + 12;
			if (folderEditor || commonBulkEditor) {
				bottom = Math.max(bottom, folderNamePanelBottom);
			}
			UiStyle.drawPanelContainer(guiGraphics, detailsLeft, top, detailsWidth, Math.max(1, bottom - top));
		}
		if (detailsScrollWidth <= 0 || detailsScrollBottom <= detailsScrollTop) {
			return;
		}
		int colGap = 10;
		int cardW = Math.max(120, (detailsScrollWidth - colGap) / 2);
		int labelCardX = detailsScrollLeft;
		int blockCardX = detailsScrollLeft + cardW + colGap;
		int cardTop = detailsScrollTop;
		boolean advancedVisible = advancedWidgetVisible(lockedToggleRow) || advancedWidgetVisible(openClumpToggleButton) || advancedWidgetVisible(groupCollapseDistanceSlider);
		boolean drawCompactAdvancedPanel = compactAdvancedPanel && compactAdvancedWidth > 0 && compactAdvancedHeight > 0;
		boolean drawAdvancedPanel = advancedVisible || drawCompactAdvancedPanel;
		int cardBoundaryTop = drawCompactAdvancedPanel ? compactAdvancedY : propertiesPanelTop;
		int normalCardBottom = cardBoundaryTop - 10;
		int groupCardBottom = drawAdvancedPanel ? cardBoundaryTop - 10 : detailsScrollBottom;
		int cardBottom = wideEditor ? groupCardBottom : normalCardBottom;
		int cardH = editCardHeight(cardTop, detailsScrollBottom, cardBottom, drawCompactAdvancedPanel);
		if (folderEditor || commonBulkEditor) {
			// Folder editing only uses the Name/color panel plus Advanced.
		} else if (wideEditor) {
			UiStyle.drawPanelContainer(guiGraphics, labelCardX, cardTop, detailsScrollWidth, cardH);
		} else {
			UiStyle.drawPanelContainer(guiGraphics, labelCardX, cardTop, cardW, cardH);
			UiStyle.drawPanelContainer(guiGraphics, blockCardX, cardTop, Math.max(1, detailsScrollWidth - cardW - colGap), cardH);
		}
		if (drawAdvancedPanel) {
			int advancedX = compactAdvancedX;
			int advancedY = compactAdvancedY;
			int advancedW = compactAdvancedWidth;
			int advH = compactAdvancedHeight;
			if (!drawCompactAdvancedPanel) {
				int advBottom = advancedPanelTop;
				if (lockedToggleRow != null && lockedToggleRow.visible) {
					advBottom = Math.max(advBottom, lockedToggleRow.getY() + lockedToggleRow.getHeight());
				}
				if (openClumpToggleButton != null && openClumpToggleButton.visible) {
					advBottom = Math.max(advBottom, openClumpToggleButton.getY() + openClumpToggleButton.getHeight());
				}
				if (groupCollapseDistanceSlider != null && groupCollapseDistanceSlider.visible) {
					advBottom = Math.max(advBottom, groupCollapseDistanceSlider.getY() + groupCollapseDistanceSlider.getHeight());
				}
				int minAdvH = (folderEditor || commonBulkEditor) ? 54 : 70;
				int availableAdvH = Math.max(0, detailsScrollBottom - advancedPanelTop);
				advancedX = detailsScrollLeft;
				advancedY = advancedPanelTop;
				advancedW = detailsScrollWidth;
				advH = Math.min(availableAdvH, Math.max(minAdvH, advBottom + cardPad - advancedPanelTop));
			}
			if (advH > 0) {
				UiStyle.drawPanelContainer(guiGraphics, advancedX, advancedY, advancedW, advH);
				if (!drawCompactAdvancedPanel || advH >= 42) {
					guiGraphics.drawString(font, Component.literal("Advanced").withStyle(Style.EMPTY.withBold(true)), advancedX + cardPad, advancedY + 8, UiTheme.TEXT, false);
				}
			}
		}
	}

	private static boolean advancedWidgetVisible(AbstractWidget widget) {
		return widget != null && widget.visible;
	}

	private static int topFieldsBottom(EditBox nameField, EditBox xField, EditBox yField, EditBox zField, AbstractWidget copyCoordsButton) {
		int bottom = nameField.getY() + nameField.getHeight();
		bottom = Math.max(bottom, visibleBottom(xField));
		bottom = Math.max(bottom, visibleBottom(yField));
		bottom = Math.max(bottom, visibleBottom(zField));
		bottom = Math.max(bottom, visibleBottom(copyCoordsButton));
		return bottom;
	}

	private static int visibleBottom(AbstractWidget widget) {
		return widget != null && widget.visible ? widget.getY() + widget.getHeight() : Integer.MIN_VALUE;
	}

	static int editCardHeight(int cardTop, int detailsScrollBottom, int cardBottom, boolean compactAdvancedPanel) {
		int requestedHeight = cardBottom - cardTop;
		if (!compactAdvancedPanel) {
			requestedHeight = Math.min(detailsScrollBottom - cardTop, requestedHeight);
		}
		return Math.max(120, requestedHeight);
	}

	static void renderTopFieldLabels(GuiGraphics guiGraphics, Font font, EditBox nameField, EditBox xField, EditBox yField, EditBox zField) {
		if (nameField == null || !nameField.visible) {
			return;
		}
		int labelY = nameField.getY() - font.lineHeight - 3;
		guiGraphics.drawString(font, Component.literal("Name"), nameField.getX(), labelY, UiTheme.TEXT_SUBTLE, false);
		if (xField != null && xField.visible) {
			guiGraphics.drawString(font, Component.literal("X"), xField.getX(), xField.getY() - font.lineHeight - 3, UiTheme.TEXT_SUBTLE, false);
		}
		if (yField != null && yField.visible) {
			guiGraphics.drawString(font, Component.literal("Y"), yField.getX(), yField.getY() - font.lineHeight - 3, UiTheme.TEXT_SUBTLE, false);
		}
		if (zField != null && zField.visible) {
			guiGraphics.drawString(font, Component.literal("Z"), zField.getX(), zField.getY() - font.lineHeight - 3, UiTheme.TEXT_SUBTLE, false);
		}
	}

	static void renderFolderToggleIcon(
		GuiGraphics guiGraphics,
		Font font,
		AbstractWidget folderToggleButton,
		boolean rootScope,
		boolean folderScopeWithGroups,
		boolean folderToggleOpen,
		ResourceLocation icon
	) {
		if (guiGraphics == null || folderToggleButton == null || !folderToggleButton.visible) {
			return;
		}
		int x = folderToggleButton.getX();
		int y = folderToggleButton.getY();
		int w = folderToggleButton.getWidth();
		int h = folderToggleButton.getHeight();
		boolean enabled = folderToggleButton.active;
		if (!rootScope && folderScopeWithGroups) {
			String glyph = folderToggleOpen ? "v" : ">";
			int textX = x + (w - font.width(glyph)) / 2;
			int textY = y + (h - font.lineHeight) / 2 + 1;
			guiGraphics.drawString(font, Component.literal(glyph), textX, textY, enabled ? 0xFFE6E6E6 : 0xFF8A8A8A, false);
			return;
		}
		int iconW = Math.max(1, Math.min(16, w - 8));
		int iconH = Math.max(1, Math.min(16, h - 8));
		int iconX = x + (w - iconW) / 2;
		int iconY = y + (h - iconH) / 2;
		WaypointListRenderUtil.blitTintedScaledFolderIcon(guiGraphics, icon, iconX, iconY, iconW, iconH, enabled ? 0xFFFFFFFF : 0xFF8A8A8A);
	}

	static void renderAdvancedCollapseDistanceRow(
		GuiGraphics guiGraphics,
		Font font,
		AbstractWidget groupCollapseDistanceSlider,
		int detailsScrollLeft,
		int detailsScrollWidth,
		int mouseX,
		int mouseY,
		ResourceLocation icon
	) {
		if (guiGraphics == null || groupCollapseDistanceSlider == null || !groupCollapseDistanceSlider.visible) {
			return;
		}
		if (groupCollapseDistanceSlider instanceof WaypointRangedFloatSlider slider && !slider.isEmbeddedRow()) {
			return;
		}
		int rowX = detailsScrollLeft + 10;
		int rowW = Math.max(0, detailsScrollWidth - 20);
		int rowY = groupCollapseDistanceSlider.getY();
		int rowH = groupCollapseDistanceSlider.getHeight();
		if (rowW <= 0 || rowH <= 0) {
			return;
		}
		boolean hovered = mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= rowY && mouseY <= rowY + rowH;
		UiStyle.drawRowBackground(guiGraphics, rowX, rowY, rowW, rowH, hovered, false, groupCollapseDistanceSlider.active);
		int iconSize = 16;
		int iconX = rowX + 10;
		int iconY = rowY + Math.max(0, (rowH - iconSize) / 2) - 1;
		WaypointListRenderUtil.blitTintedScaledIcon(guiGraphics, icon, iconX, iconY, iconSize, iconSize, 32, groupCollapseDistanceSlider.active ? 0xFF9AA0A8 : 0xFF6C727A);
		Component label = groupCollapseDistanceSlider.active
			? Component.literal("Collapse Distance")
			: Component.literal("Collapse Distance").withStyle(net.minecraft.ChatFormatting.GRAY);
		int textX = iconX + iconSize + 7;
		int textY = rowY + Math.max(0, (rowH - font.lineHeight) / 2) - 1;
		int maxTextW = Math.max(0, groupCollapseDistanceSlider.getX() - textX - 8);
		if (font.width(label) <= maxTextW) {
			guiGraphics.drawString(font, label, textX, textY, 0xFFFFFFFF, false);
		} else if (maxTextW > font.width("...")) {
			String s = font.plainSubstrByWidth(label.getString(), maxTextW - font.width("...")) + "...";
			guiGraphics.drawString(font, Component.literal(s), textX, textY, 0xFFFFFFFF, false);
		}
	}

	static void renderEyedropperButtonIcon(GuiGraphics guiGraphics, AbstractWidget colorEyedropperButton, ResourceLocation icon) {
		if (guiGraphics == null || colorEyedropperButton == null || !colorEyedropperButton.visible) {
			return;
		}
		int size = Math.min(16, Math.max(10, Math.min(colorEyedropperButton.getWidth() - 4, colorEyedropperButton.getHeight() - 4)));
		int x = colorEyedropperButton.getX() + Math.max(0, (colorEyedropperButton.getWidth() - size) / 2);
		int y = colorEyedropperButton.getY() + Math.max(0, (colorEyedropperButton.getHeight() - size) / 2);
		WaypointListRenderUtil.blitTintedScaledIcon(guiGraphics, icon, x, y, size, size, 16, colorEyedropperButton.active ? 0xFFFFFFFF : 0xFF777777);
	}

	static void renderEyeToggleIcon(GuiGraphics guiGraphics, int x, int y, int size, boolean active, boolean open) {
		ResourceLocation icon = open ? PresetLibraryScreen.EYE_ICON : PresetLibraryScreen.EYE_CLOSED_ICON;
		int color = active ? 0xFF9AA0A8 : 0xFF6C727A;
		WaypointListRenderUtil.blitTintedScaledIcon(guiGraphics, icon, x, y, size, size, 16, color);
	}

	static void renderOpenLabelEditorIcon(GuiGraphics guiGraphics, Font font, AbstractWidget labelCustomizeButton, ResourceLocation icon, boolean largeLayout) {
		if (guiGraphics == null || labelCustomizeButton == null || !labelCustomizeButton.visible) {
			return;
		}
		String label = largeLayout ? "Edit Label" : "Open Label Editor";
		int size = 16;
		int gap = 6;
		int textW = font.width(label);
		int groupW = size + gap + textW;
		int x = labelCustomizeButton.getX() + Math.max(0, (labelCustomizeButton.getWidth() - groupW) / 2);
		int y = labelCustomizeButton.getY() + Math.max(0, (labelCustomizeButton.getHeight() - size) / 2);
		int color = labelCustomizeButton.active ? 0xFFFFFFFF : 0xFF777777;
		WaypointListRenderUtil.blitTintedScaledIcon(guiGraphics, icon, x, y, size, size, 16, color);
		int textY = labelCustomizeButton.getY() + Math.max(0, (labelCustomizeButton.getHeight() - font.lineHeight) / 2) + 1;
		guiGraphics.drawString(font, Component.literal(label), x + size + gap, textY, color, false);
	}

	static void renderClumpToggleIcon(GuiGraphics guiGraphics, ResourceLocation icon, int x, int y, int size, boolean active) {
		WaypointListRenderUtil.blitTintedScaledIcon(guiGraphics, icon, x, y, size, size, 32, active ? 0xFF9AA0A8 : 0xFF6C727A);
	}

	static void renderLockToggleIcon(GuiGraphics guiGraphics, ResourceLocation icon, int x, int y, int size, boolean active) {
		WaypointListRenderUtil.renderLockIcon(guiGraphics, icon, x, y, size, size, active ? 0xFF9AA0A8 : 0xFF6C727A, 1.0f);
	}
}







