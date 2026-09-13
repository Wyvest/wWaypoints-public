package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class WaypointListRowTextRenderer {
	private WaypointListRowTextRenderer() {
	}

	static void renderLabelAndMarkers(
		GuiGraphics guiGraphics,
		Font font,
		Waypoint waypoint,
		int textX,
		int rowRight,
		int drawY,
		float entryAnim,
		int listRowHeight,
		boolean showDropIntoRow,
		boolean isDropTarget,
		boolean showDropIntoIntentOnly,
		Identifier lockIconTexture,
		String hoverDistance
	) {
		String label = WaypointListFormat.waypointLabel(waypoint, WaypointsClient.waypointManager);
		String sessionTag = "";
		int sessionTagColor = 0xFF7EDC98;
		String sendingTag = "";
		int sendingTagColor = 0xFF8FCBFF;
		float sendingTagAlpha = 1.0f;
		int lockRenderSize = 16;
		int markerX = rowRight - (lockRenderSize + 8);
		int markerY = drawY + Math.max(0, (listRowHeight - lockRenderSize) / 2);
		SharedFolderVisuals.Access sharedAccess = SharedFolderVisuals.access(waypoint);
		boolean locked = sharedAccess == null && waypoint != null && waypoint.isLocked();
		boolean hasMarker = (locked && lockIconTexture != null) || sharedAccess != null;
		int labelRightLimit = rowRight - 6;
		if (hasMarker) {
			labelRightLimit = Math.min(labelRightLimit, markerX - 6);
		}
		int distanceX = labelRightLimit - font.width(hoverDistance);
		boolean showDistance = !hoverDistance.isEmpty() && distanceX >= textX;
		if (showDistance) labelRightLimit = distanceX - 6;

		int tagWidth = sessionTag.isEmpty() ? 0 : font.width(" " + sessionTag);
		int sendingTagWidth = sendingTag.isEmpty() ? 0 : font.width(" " + sendingTag);
		label = WaypointListFormat.ellipsize(font, label, Math.max(0, labelRightLimit - textX - tagWidth - sendingTagWidth));

		boolean hidden = WaypointListRules.isHiddenInList(waypoint);
		int textColor = hidden ? 0xFF8FA0B3 : 0xFFE6E6E6;
		int labelY = drawY + 7;
		guiGraphics.drawString(font, Component.literal(label), textX, labelY, scaleAlpha(textColor, entryAnim), false);
		if (showDistance) {
			guiGraphics.drawString(font, Component.literal(hoverDistance), distanceX, labelY,
				scaleAlpha(textColor, entryAnim), false);
		}
		int suffixX = textX + font.width(label);
		if (!sessionTag.isEmpty()) {
			guiGraphics.drawString(font, Component.literal(" " + sessionTag), suffixX, labelY, scaleAlpha(sessionTagColor, entryAnim), false);
			suffixX += font.width(" " + sessionTag);
		}
		if (!sendingTag.isEmpty()) {
			guiGraphics.drawString(
				font,
				Component.literal(" " + sendingTag),
				suffixX,
				labelY,
				scaleAlpha(sendingTagColor, entryAnim * sendingTagAlpha),
				false
			);
		}
		if (hidden && label != null && !label.isEmpty()) {
			int labelW = font.width(label);
			int strikeY = labelY + Math.max(1, font.lineHeight / 2);
			int strikeX0 = textX;
			int strikeX1 = Math.min(labelRightLimit, textX + labelW);
			if (strikeX1 > strikeX0) {
				guiGraphics.fill(strikeX0, strikeY, strikeX1, strikeY + 1, scaleAlpha(0xFF5A6068, entryAnim));
			}
		}
		if (showDropIntoRow && isDropTarget && !showDropIntoIntentOnly) {
			int arrowX = rowRight - 10;
			if (hasMarker && arrowX > markerX - 10) {
				arrowX = markerX - 10;
			}
			guiGraphics.drawString(font, Component.literal(">"), arrowX, drawY + 7, scaleAlpha(0xFFB9E6C8, entryAnim), false);
		}
		if (locked && waypoint != null && lockIconTexture != null) {
			WaypointListRenderUtil.renderLockIcon(guiGraphics, lockIconTexture, markerX, markerY, lockRenderSize, lockRenderSize, waypoint.getColor(), entryAnim);
		} else if (sharedAccess != null && waypoint != null) {
			renderSharedAccess(guiGraphics, waypoint, sharedAccess, markerX, markerY, entryAnim);
		}
	}

	private static void renderSharedAccess(GuiGraphics graphics, Waypoint folder, SharedFolderVisuals.Access access,
		int markerX, int markerY, float alpha) {
		Identifier icon;
		int nativeSize;
		if (access == SharedFolderVisuals.Access.OWNER) {
			icon = SharedFolderVisuals.OWNER_ICON;
			nativeSize = 16;
		} else {
			String role = access == SharedFolderVisuals.Access.EDITOR ? "Editor" : "Viewer";
			icon = SharingPeopleRow.permissionIcon(role);
			nativeSize = SharingPeopleRow.permissionIconSize(role);
		}
		int x = markerX + (16 - nativeSize) / 2;
		int y = markerY + (16 - nativeSize) / 2;
		int tint = scaleAlpha(0xFF000000 | (folder.getColor() & 0xFFFFFF), alpha);
		// Native-size integer rendering preserves the supplied pixel art without resampling blur.
		WaypointListRenderUtil.blitTintedScaledIcon(graphics, icon, x, y, nativeSize, nativeSize, nativeSize, tint);
	}

	private static int scaleAlpha(int argb, float scale) {
		int a = ColorUtil.clampChannel(Math.round(((argb >>> 24) & 255) * Mth.clamp(scale, 0.0F, 1.0F)));
		return (argb & 0x00FFFFFF) | (a << 24);
	}
}







