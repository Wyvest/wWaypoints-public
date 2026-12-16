package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** Shared roster appearance; each sharing mode owns its permissions and actions. */
final class SharingPeopleRow {
	static final Identifier VIEWER_ICON = com.wwaypoints.client.compat.CompatId.of(
		"wwaypoints", "textures/gui/icons/eye_icon.png");
	static final Identifier EDITOR_ICON = com.wwaypoints.client.compat.CompatId.of(
		"wwaypoints", "textures/gui/icons/pencil2.png");
	/** Faint amber outline of a pending invitation row; the native editor reuses it. */
	static final int PENDING_OUTLINE = 0x807F6539;

	private SharingPeopleRow() { }

	static Identifier permissionIcon(String role) {
		if (role != null && (role.startsWith("Owner") || role.startsWith("Leader")))
			return SharedFolderVisuals.OWNER_ICON;
		if ("Viewer".equals(role)) return VIEWER_ICON;
		if ("Editor".equals(role)) return EDITOR_ICON;
		return null;
	}

	static int permissionIconSize(String role) {
		return "Viewer".equals(role) ? 14 : 16;
	}

	static void render(GuiGraphics graphics, Font font, int x, int y, int width, int height,
		String username, String role, boolean controls, boolean owner, boolean pending) {
		render(graphics, font, x, y, width, height, username, role, controls, owner, pending,
			controls && width >= 350 ? 189 : 0, null, true);
	}

	static void render(GuiGraphics graphics, Font font, int x, int y, int width, int height,
		String username, String role, boolean controls, boolean owner, boolean pending, int reservedControlsWidth) {
		render(graphics, font, x, y, width, height, username, role, controls, owner, pending,
			reservedControlsWidth, null, true);
	}

	static void render(GuiGraphics graphics, Font font, int x, int y, int width, int height,
		String username, String role, boolean controls, boolean owner, boolean pending, int reservedControlsWidth,
		Boolean connected, boolean paid) {
		render(graphics, font, x, y, width, height, username, role, controls, owner, pending,
			reservedControlsWidth, connected, paid, "");
	}

	static void render(GuiGraphics graphics, Font font, int x, int y, int width, int height,
		String username, String role, boolean controls, boolean owner, boolean pending, int reservedControlsWidth,
		Boolean connected, boolean paid, String inlineStatus) {
		render(graphics, font, x, y, width, height, username, role, controls, owner, pending,
			reservedControlsWidth, connected, paid, inlineStatus, false);
	}

	static void render(GuiGraphics graphics, Font font, int x, int y, int width, int height,
		String username, String role, boolean controls, boolean owner, boolean pending, int reservedControlsWidth,
		Boolean connected, boolean paid, String inlineStatus, boolean partyMember) {
		graphics.fill(x, y, x + width, y + height, UiTheme.CONTROL_BG_STRONG);
		GuiCompat.renderOutline(graphics, x, y, width, height, pending ? PENDING_OUTLINE : UiTheme.CONTROL_BORDER);
		if (pending && !controls) {
			graphics.fill(x, y + 1, x + 2, y + height - 1, 0xFFE4B76B);
			int badgeY = y + (height - 20) / 2;
			graphics.fill(x + width - 70, badgeY, x + width - 8, badgeY + 20, 0x604F3D22);
			graphics.drawString(font, "Pending", x + width - 63, badgeY + 6, 0xFFFFD38B, false);
		}
		int faceY = y + (height - 24) / 2;
		boolean hasRole = role != null && !role.isBlank();
		int textBlockHeight = hasRole ? font.lineHeight * 2 + 5 : font.lineHeight;
		int textY = y + (height - textBlockHeight) / 2;
		SharePlayerFace.render(graphics, username, x + 8, faceY, 24);
		int textWidth = Math.max(20, width - 52 - (pending ? Math.max(70, reservedControlsWidth) : reservedControlsWidth));
		int nameX = x + 42;
		String visibleName = UiRenderUtil.ellipsize(font, username, textWidth);
		graphics.drawString(font, visibleName, nameX, textY, UiTheme.TEXT, false);
		if (!hasRole) return;
		int roleX = x + 42;
		int roleColor = roleColor(connected, paid, owner);
		if (partyMember && paid && !pending && !owner) {
			PartyPowerActionVisuals.bolt(graphics, roleX, textY + font.lineHeight, 0xFFFFC857);
			roleX += PartyPowerActionVisuals.ICON_WIDTH + 4;
		}
		Identifier permissionIcon = permissionIcon(role);
		if (permissionIcon != null) {
			int sourceSize = permissionIconSize(role);
			int drawSize = sourceSize;
			WaypointListRenderUtil.blitTintedScaledIcon(graphics, permissionIcon, roleX,
				textY + font.lineHeight, drawSize, drawSize, sourceSize,
				roleColor);
			roleX += drawSize + 4;
		}
		int roleY = textY + font.lineHeight + 5;
		graphics.drawString(font, role, roleX, roleY, roleColor, false);
		if (inlineStatus != null && !inlineStatus.isBlank()) {
			int statusX = roleX + font.width(role);
			String status = " · " + inlineStatus;
			int available = Math.max(0, x + width - reservedControlsWidth - 8 - statusX);
			graphics.drawString(font, UiRenderUtil.ellipsize(font, status, available), statusX, roleY,
				paid ? 0xFFFFC857 : 0xFF9AA3B2, false);
		}
	}

	static int roleColor(Boolean connected, boolean paid, boolean owner) {
		if (connected != null) return paid ? 0xFFFFC857 : 0xFF9AA3B2;
		return owner ? (paid ? 0xFFFFC857 : 0xFF9AA3B2) : UiTheme.TEXT_MUTED;
	}
}
