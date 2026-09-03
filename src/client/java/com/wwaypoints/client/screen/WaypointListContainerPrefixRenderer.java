package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Set;
import java.util.function.BiFunction;

final class WaypointListContainerPrefixRenderer {
	private WaypointListContainerPrefixRenderer() {
	}

	static int renderPrefix(
		GuiGraphics guiGraphics,
		Font font,
		ListEntry entry,
		int textX,
		int drawY,
		int rowHeight,
		boolean filterActive,
		Set<String> foldedFolderIds,
		Set<String> closingFolderIds,
		Set<String> foldedGroupIds,
		Set<String> closingGroupIds,
		boolean showDropIntoRow,
		boolean isDropTarget,
		float entryAnim,
		int folderIconTextGap,
		BiFunction<String, Boolean, ResourceLocation> folderIconTexture
	) {
		if (entry.folderHeader) {
			Waypoint waypoint = entry.waypoint;
			String folderId = waypoint != null ? waypoint.getId() : null;
			boolean folded = (folderId != null && !filterActive && (foldedFolderIds.contains(folderId) || closingFolderIds.contains(folderId)))
				|| WaypointListRules.isHiddenInList(waypoint);
			ResourceLocation icon = folderIconTexture.apply(folderId, folded);
			int tintArgb = 0xFF000000 | (waypoint.getColor() & 0xFFFFFF);
			if (showDropIntoRow && isDropTarget) {
				tintArgb = WaypointListRules.brightenColor(tintArgb, 0.35f);
			}
			tintArgb = scaleAlpha(tintArgb, entryAnim);
			int iconW = Math.max(1, WaypointListScreen.FOLDER_FOLD_BUTTON_W);
			int iconH = Math.max(1, WaypointListScreen.FOLDER_FOLD_BUTTON_W);
			int iconX = textX;
			int iconY = drawY + (rowHeight - iconH) / 2;
			boolean sharedFolder = SharedFolderVisuals.isSharedFolder(waypoint);
			if (sharedFolder) {
				WaypointListRenderUtil.blitAnalogousGradientFolderIcon(guiGraphics, icon, iconX, iconY, iconW, iconH, tintArgb);
				UiIconEffects.renderEnchantmentGlint(guiGraphics, icon, iconX, iconY, iconW, iconH, 16, entryAnim);
			} else {
				WaypointListRenderUtil.blitTintedScaledFolderIcon(guiGraphics, icon, iconX, iconY, iconW, iconH, tintArgb);
			}
			return textX + WaypointListScreen.FOLDER_FOLD_BUTTON_W + folderIconTextGap;
		}
		if (entry.groupHeader) {
			Waypoint waypoint = entry.waypoint;
			String groupId = waypoint != null ? waypoint.getId() : null;
			boolean folded = (groupId != null && !filterActive && (foldedGroupIds.contains(groupId) || closingGroupIds.contains(groupId)))
				|| WaypointListRules.isHiddenInList(waypoint);
			String glyph = folded ? ">" : "v";
			int glyphColor = showDropIntoRow && isDropTarget ? 0xFFEAF6FF : 0xFFB8B8B8;
			guiGraphics.drawString(font, Component.literal(glyph), textX, drawY + 7, scaleAlpha(glyphColor, entryAnim), false);
			return textX + WaypointListScreen.GROUP_FOLD_BUTTON_W;
		}
		return textX;
	}

	private static int scaleAlpha(int argb, float scale) {
		int a = ColorUtil.clampChannel(Math.round(((argb >>> 24) & 255) * Mth.clamp(scale, 0.0F, 1.0F)));
		return (argb & 0x00FFFFFF) | (a << 24);
	}
}







