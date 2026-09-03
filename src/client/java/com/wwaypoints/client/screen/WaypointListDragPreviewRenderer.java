package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.WaypointsClient;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class WaypointListDragPreviewRenderer {
	private WaypointListDragPreviewRenderer() {
	}

	static void renderMultiBadge(GuiGraphics guiGraphics, Font font, double mouseX, double mouseY, int count, boolean showInvalid) {
		String badge = "x" + count;
		int badgeSize = Math.max(18, font.width(badge) + 10);
		int badgeX = (int)Math.round(mouseX - (badgeSize / 2.0));
		int badgeY = (int)Math.round(mouseY - (badgeSize / 2.0));
		int badgeBg = showInvalid ? 0xFF6A2A2A : 0xFF2B3C4F;
		guiGraphics.fill(badgeX, badgeY, badgeX + badgeSize, badgeY + badgeSize, badgeBg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, badgeX, badgeY, badgeSize, badgeSize, 0xFF7FA9D4);
		int textY = badgeY + Math.max(0, (badgeSize - font.lineHeight) / 2) + 1;
		guiGraphics.drawCenteredString(font, Component.literal(badge), badgeX + (badgeSize / 2), textY, 0xFFE6F1FF);
	}

	static PreviewLayout layout(
		Font font,
		double mouseX,
		double mouseY,
		double dragClickOffsetX,
		double dragClickOffsetY,
		int listWidth,
		int listInnerPadding,
		int listRowHeight,
		int indent,
		String label,
		boolean folderHeader,
		boolean groupHeader,
		boolean hasIcon,
		int folderFoldButtonW,
		int folderIconTextGap,
		int groupFoldButtonW
	) {
		int indentPixels = indent * 14;
		int labelW = font.width(label);
		int contentX = listInnerPadding + indentPixels;
		int extra = 0;
		if (folderHeader) {
			extra += folderFoldButtonW + folderIconTextGap;
		} else if (groupHeader) {
			extra += groupFoldButtonW;
		}
		if (hasIcon) {
			extra += 18;
		}
		int previewW = Math.max(80, contentX + extra + labelW + 10);
		int clampOffsetX = (int)Math.min(dragClickOffsetX, Math.max(6, previewW - 6));
		int previewX = (int)Math.round(mouseX - clampOffsetX);
		int previewY = (int)Math.round(mouseY - dragClickOffsetY);
		return new PreviewLayout(indentPixels, previewX, previewY, previewW, listRowHeight, previewX + contentX);
	}

	static void renderFrame(GuiGraphics guiGraphics, int previewX, int previewY, int previewW, int previewH) {
		guiGraphics.fill(previewX + 2, previewY + 2, previewX + previewW + 2, previewY + previewH + 2, 0x66000000);
		guiGraphics.fill(previewX, previewY, previewX + previewW, previewY + previewH, 0xCC1B232B);
		guiGraphics.fill(previewX, previewY, previewX + previewW, previewY + 1, 0x805D86A8);
		guiGraphics.fill(previewX, previewY + previewH - 1, previewX + previewW, previewY + previewH, 0x805D86A8);
	}

	static void renderStripe(GuiGraphics guiGraphics, int previewX, int previewY, int previewH, int indentPixels, int colorRgb) {
		int stripeX0 = previewX + 2 + indentPixels;
		int stripeColor = 0xFF000000 | (colorRgb & 0xFFFFFF);
		guiGraphics.fill(stripeX0, previewY + 4, stripeX0 + 2, previewY + previewH - 4, stripeColor);
	}

	static void renderGroupGlyph(GuiGraphics guiGraphics, Font font, int textX, int previewY) {
		guiGraphics.drawString(font, Component.literal(">"), textX, previewY + 7, 0xFFB8B8B8, false);
	}

	static void renderFolderIcon(
		GuiGraphics guiGraphics,
		ResourceLocation icon,
		int textX,
		int previewY,
		int previewH,
		int foldButtonW,
		int tintArgb,
		boolean enchanted
	) {
		int iconW = Math.max(1, Math.min(foldButtonW, previewH - 6));
		int iconH = iconW;
		int iconX = textX + 1;
		int iconY = previewY + (previewH - iconH) / 2;
		if (enchanted) {
			WaypointListRenderUtil.blitAnalogousGradientFolderIcon(guiGraphics, icon, iconX, iconY, iconW, iconH, tintArgb);
			UiIconEffects.renderEnchantmentGlint(guiGraphics, icon, iconX, iconY, iconW, iconH, 16, 1.0F);
		} else {
			WaypointListRenderUtil.blitTintedScaledFolderIcon(guiGraphics, icon, iconX, iconY, iconW, iconH, tintArgb);
		}
	}

	static int renderHeaderPrefix(
		GuiGraphics guiGraphics,
		Font font,
		PreviewLayout layout,
		boolean folderHeader,
		boolean groupHeader,
		ResourceLocation folderIcon,
		int folderTintArgb,
		boolean enchantedFolder,
		int folderFoldButtonW,
		int folderIconTextGap,
		int groupFoldButtonW
	) {
		int textX = layout.textX();
		if (folderHeader) {
			renderFolderIcon(guiGraphics, folderIcon, textX, layout.previewY(), layout.previewH(), folderFoldButtonW, folderTintArgb, enchantedFolder);
			return textX + folderFoldButtonW + folderIconTextGap;
		}
		if (groupHeader) {
			renderGroupGlyph(guiGraphics, font, textX, layout.previewY());
			return textX + groupFoldButtonW;
		}
		return textX;
	}

	static void renderInitialBox(GuiGraphics guiGraphics, Font font, String letter, int textX, int previewY, int previewH, int colorRgb) {
		String drawLetter = letter != null ? letter : "";
		int boxSize = 14;
		int boxX = textX;
		int boxY = previewY + Math.max(0, (previewH - boxSize) / 2);
		guiGraphics.fill(boxX, boxY, boxX + boxSize, boxY + boxSize, 0x20101010);
		int outlineColor = 0xFF000000 | (colorRgb & 0xFFFFFF);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, boxX, boxY, boxSize, boxSize, outlineColor);
		int ly = boxY + Math.max(0, (boxSize - font.lineHeight) / 2) + 1;
		guiGraphics.drawCenteredString(font, Component.literal(drawLetter), boxX + (boxSize / 2), ly, 0xFFFFFFFF);
	}

	static void renderLabel(GuiGraphics guiGraphics, Font font, String label, int textX, int previewY) {
		guiGraphics.drawString(font, Component.literal(label), textX, previewY + 7, 0xFFE6E6E6, false);
	}

	static void renderBlockIconIfVisible(GuiGraphics guiGraphics, String iconId, int iconX, int iconY, boolean fullyVisible) {
		if (fullyVisible) {
			try {
				WaypointIcons.renderIcon(guiGraphics, iconId, iconX, iconY);
			} catch (Exception ignored) {
			}
		}
	}

	static void renderInvalidBorder(GuiGraphics guiGraphics, int previewX, int previewY, int previewW, int previewH) {
		int border = 0xFF7A2A2A;
		guiGraphics.fill(previewX, previewY, previewX + previewW, previewY + 1, border);
		guiGraphics.fill(previewX, previewY + previewH - 1, previewX + previewW, previewY + previewH, border);
	}

	static void renderPreview(
		GuiGraphics guiGraphics,
		Font font,
		double mouseX,
		double mouseY,
		ListEntry entry,
		boolean showInvalid,
		double dragClickOffsetX,
		double dragClickOffsetY,
		int listWidth,
		int listInnerPadding,
		int listRowHeight,
		String label,
		IconElement.Source rowIconSource,
		Supplier<String> blockIconId,
		Supplier<String> customIconFile,
		ResourceLocation folderOpenIcon,
		int folderFoldButtonW,
		int folderIconTextGap,
		int groupFoldButtonW,
		RectVisibility rectVisibility,
		CustomIconRenderer customIconRenderer
	) {
		Waypoint waypoint = entry.waypoint;
		boolean showInitial = rowIconSource == IconElement.Source.FIRST_LETTER;
		boolean showIcon = rowIconSource == IconElement.Source.BLOCK;
		boolean showCustomIcon = rowIconSource == IconElement.Source.CUSTOM;
		PreviewLayout layout = layout(
			font,
			mouseX,
			mouseY,
			dragClickOffsetX,
			dragClickOffsetY,
			listWidth,
			listInnerPadding,
			listRowHeight,
			entry.indent,
			label,
			entry.folderHeader,
			entry.groupHeader,
			showInitial || showIcon || showCustomIcon,
			folderFoldButtonW,
			folderIconTextGap,
			groupFoldButtonW
		);

		renderFrame(guiGraphics, layout.previewX(), layout.previewY(), layout.previewW(), layout.previewH());
		renderStripe(guiGraphics, layout.previewX(), layout.previewY(), layout.previewH(), layout.indentPixels(), waypoint.getColor());
		int textX = renderHeaderPrefix(
			guiGraphics,
			font,
			layout,
			entry.folderHeader,
			entry.groupHeader,
			folderOpenIcon,
			WaypointListRules.brightenColor(0xFF000000 | (waypoint.getColor() & 0xFFFFFF), 0.2f),
			SharedFolderVisuals.isSharedFolder(waypoint),
			folderFoldButtonW,
			folderIconTextGap,
			groupFoldButtonW
		);

		if (showInitial) {
			ModConfig cfg = WaypointsClient.getConfig();
			String letter = waypoint.getFirstLetterOrW();
			if (cfg != null && cfg.initialAlwaysCapitalize && letter != null && !letter.isEmpty()) {
				letter = letter.toUpperCase(Locale.ROOT);
			}
			if (letter == null) {
				letter = "";
			}
			renderInitialBox(guiGraphics, font, letter, textX, layout.previewY(), layout.previewH(), waypoint.getColor());
			textX += 18;
		} else if (showIcon) {
			int iconX = textX;
			int iconY = layout.previewY() + 3;
			boolean fullyVisible = rectVisibility != null && rectVisibility.fullyInside(iconX, iconY, 16, 16);
			if (fullyVisible) {
				renderBlockIconIfVisible(guiGraphics, blockIconId.get(), iconX, iconY, true);
			}
			textX += 18;
		} else if (showCustomIcon) {
			if (customIconRenderer != null) {
				customIconRenderer.render(guiGraphics, customIconFile.get(), textX, layout.previewY() + 3, 16, 16);
			}
			textX += 18;
		}

		renderLabel(guiGraphics, font, label, textX, layout.previewY());
		if (showInvalid) {
			renderInvalidBorder(guiGraphics, layout.previewX(), layout.previewY(), layout.previewW(), layout.previewH());
		}
	}

	static void renderScreenPreview(
		GuiGraphics guiGraphics,
		Font font,
		double mouseX,
		double mouseY,
		ListEntry entry,
		boolean multiDragging,
		boolean showInvalid,
		int dragSelectionCount,
		double dragClickOffsetX,
		double dragClickOffsetY,
		int listWidth,
		int listInnerPadding,
		int listRowHeight,
		Supplier<IconElement.Source> rowIconSource,
		Supplier<String> blockIconId,
		Supplier<String> customIconFile,
		ResourceLocation folderOpenIcon,
		int folderFoldButtonW,
		int folderIconTextGap,
		int groupFoldButtonW,
		RectVisibility rectVisibility,
		CustomIconRenderer customIconRenderer
	) {
		if (guiGraphics == null || entry == null || entry.waypoint == null) {
			return;
		}
		if (multiDragging) {
			renderMultiBadge(guiGraphics, font, mouseX, mouseY, dragSelectionCount, showInvalid);
			return;
		}
		String label = WaypointListFormat.waypointLabel(entry.waypoint, WaypointsClient.waypointManager);
		int maxLabelW = Math.min(listWidth - 40, 240);
		label = WaypointListFormat.ellipsize(font, label, maxLabelW);
		IconElement.Source source = rowIconSource.get();
		renderPreview(
			guiGraphics,
			font,
			mouseX,
			mouseY,
			entry,
			showInvalid,
			dragClickOffsetX,
			dragClickOffsetY,
			listWidth,
			listInnerPadding,
			listRowHeight,
			label,
			source,
			blockIconId,
			customIconFile,
			folderOpenIcon,
			folderFoldButtonW,
			folderIconTextGap,
			groupFoldButtonW,
			rectVisibility,
			customIconRenderer
		);
	}

	@FunctionalInterface
	interface RectVisibility {
		boolean fullyInside(int x, int y, int width, int height);
	}

	@FunctionalInterface
	interface CustomIconRenderer {
		void render(GuiGraphics guiGraphics, String filename, int x, int y, int width, int height);
	}

	record PreviewLayout(int indentPixels, int previewX, int previewY, int previewW, int previewH, int textX) {
	}
}







