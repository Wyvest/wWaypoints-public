package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.util.Mth;

/** Shared-folder identity and strong blue-offset gradient rules for waypoint-list UI. */
final class SharedFolderVisuals {
	static final float GLINT_STRENGTH = 1.5F;
	private static final int ULTRA_BLUE = 0x586BFF;

	private SharedFolderVisuals() {
	}

	static boolean isSharedFolder(Waypoint waypoint) {
		return SharedFolderDraftService.isDraft(waypoint)
			|| isPartyFolder(waypoint)
			|| (waypoint != null
				&& waypoint.getType() == Waypoint.Type.FOLDER
				&& WaypointSharingService.get().sharedFolderFor(waypoint) != null);
	}

	private static boolean isPartyFolder(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) return false;
		String partyFolderId = PartySyncService.get().snapshot().localFolderId();
		return waypoint.getId().equals(partyFolderId);
	}

	static int ultraGradientArgb(int baseArgb, float progress) {
		int alpha = (baseArgb >>> 24) & 0xFF;
		float[] hsv = ColorUtil.rgbToHsv(baseArgb & 0xFFFFFF);
		float t = Mth.clamp(progress, 0.0F, 1.0F);
		float baseValue = Mth.clamp(hsv[2] * (0.88F + t * 0.16F) + t * 0.025F, 0.0F, 1.0F);
		int baseRgb = ColorUtil.hsvToRgb(hsv[0], hsv[1], baseValue);
		float blueWeight = 0.08F + 0.78F * (float)Math.pow(1.0F - t, 1.35D);
		return (alpha << 24) | mixRgb(baseRgb, ULTRA_BLUE, blueWeight);
	}

	private static int mixRgb(int baseRgb, int overlayRgb, float overlayWeight) {
		float weight = Mth.clamp(overlayWeight, 0.0F, 1.0F);
		float baseWeight = 1.0F - weight;
		int red = Math.round(((baseRgb >> 16) & 0xFF) * baseWeight + ((overlayRgb >> 16) & 0xFF) * weight);
		int green = Math.round(((baseRgb >> 8) & 0xFF) * baseWeight + ((overlayRgb >> 8) & 0xFF) * weight);
		int blue = Math.round((baseRgb & 0xFF) * baseWeight + (overlayRgb & 0xFF) * weight);
		return (red << 16) | (green << 8) | blue;
	}
}
