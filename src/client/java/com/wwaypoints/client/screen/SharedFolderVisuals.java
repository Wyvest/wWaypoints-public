package com.wwaypoints.client.screen;

import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.util.Mth;
import net.minecraft.resources.Identifier;

/** Shared-folder identity and strong blue-offset gradient rules for waypoint-list UI. */
final class SharedFolderVisuals {
	static final float GLINT_STRENGTH = 1.5F;
	static final Identifier OWNER_ICON = com.wwaypoints.client.compat.CompatId.of(
		"wwaypoints", "textures/gui/icons/crown.png");
	private static final int ULTRA_BLUE = 0x586BFF;
	enum Access { OWNER, EDITOR, VIEWER }

	private SharedFolderVisuals() {
	}

	static boolean isSharedFolder(Waypoint waypoint) {
		return SharedFolderDraftService.isDraft(waypoint)
			|| isPartyFolder(waypoint)
			|| (waypoint != null
				&& waypoint.getType() == Waypoint.Type.FOLDER
				&& WaypointSharingService.get().sharedFolderFor(waypoint) != null);
	}

	/** Drafts keep their editing workflow, but only synchronized folders receive the gradient. */
	static boolean usesSharedGradient(Waypoint waypoint) {
		if (SharedFolderDraftService.isDraft(waypoint)) return false;
		return isPartyFolder(waypoint)
			|| (waypoint != null
				&& waypoint.getType() == Waypoint.Type.FOLDER
				&& WaypointSharingService.get().sharedFolderFor(waypoint) != null);
	}

	static Access access(Waypoint waypoint) {
		if (!isSharedFolder(waypoint)) return null;
		var party = PartySyncService.get().snapshot();
		if (waypoint != null && waypoint.getId().equals(party.localFolderId())) {
			return party.owned() ? Access.OWNER : Access.EDITOR;
		}
		var sharing = WaypointSharingService.get();
		var folder = sharing.sharedFolderFor(waypoint);
		if (folder == null || folder.owned()) return Access.OWNER;
		return sharing.canEditFolder(folder) ? Access.EDITOR : Access.VIEWER;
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
		// Blue-on-blue needs a deeper shadow to remain visible at folder-icon size.
		if (hsv[0] >= 0.48F && hsv[0] <= 0.70F && hsv[1] > 0.25F) {
			float shadow = 0.95F * (float)Math.pow(1.0F - t, 0.85D);
			return (alpha << 24) | mixRgb(baseRgb, 0x101B98, shadow);
		}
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
