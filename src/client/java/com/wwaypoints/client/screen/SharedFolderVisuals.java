package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.util.Mth;

/** Shared-folder identity and analogous-color rendering rules for waypoint-list UI. */
final class SharedFolderVisuals {
	static final float GLINT_STRENGTH = 1.5F;

	private SharedFolderVisuals() {
	}

	static boolean isSharedFolder(Waypoint waypoint) {
		return SharedFolderDraftService.isDraft(waypoint)
			|| (waypoint != null
				&& waypoint.getType() == Waypoint.Type.FOLDER
				&& WaypointSharingService.get().sharedFolderFor(waypoint) != null);
	}

	static int analogousGradientArgb(int baseArgb, float progress) {
		int alpha = (baseArgb >>> 24) & 0xFF;
		float[] hsv = ColorUtil.rgbToHsv(baseArgb & 0xFFFFFF);
		float t = Mth.clamp(progress, 0.0F, 1.0F);
		float hueSpan = 7.0F + hsv[1] * 5.0F;
		float hue = hsv[0] + (t * 2.0F - 1.0F) * hueSpan;
		float saturation = hsv[1] < 0.08F
			? hsv[1]
			: Mth.clamp(hsv[1] * (0.92F + t * 0.12F), 0.0F, 1.0F);
		float value = Mth.clamp(hsv[2] * (0.88F + t * 0.16F) + t * 0.025F, 0.0F, 1.0F);
		return (alpha << 24) | ColorUtil.hsvToRgb(hue, saturation, value);
	}
}
