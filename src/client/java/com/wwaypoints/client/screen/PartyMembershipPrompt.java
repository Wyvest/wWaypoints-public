package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.SharingAuthService;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The same nonblocking sponsorship offer in the party manager and folder editors. */
final class PartyMembershipPrompt {
	static final int COMPACT_HEIGHT = 36;
	static final int COMPACT_OFFSET = COMPACT_HEIGHT + 6;
	private static final String TITLE = "Party sync is not powered";
	private static final String DESCRIPTION = "One paid member powers live waypoints for everyone.";

	private PartyMembershipPrompt() { }

	static boolean visible() {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return false;
		PartySyncService service = PartySyncService.get();
		var party = service.snapshot();
		return eligible(party.present(), service.onCurrentNetwork(), party.localOnly(), party.status());
	}

	static boolean eligible(boolean present, boolean currentNetwork, boolean localOnly, String status) {
		return present && currentNetwork && (localOnly || "access_paused".equals(status));
	}

	static boolean offerForDrop(boolean unpowered, boolean targetsParty, boolean validMove, String rejectionReason) {
		return unpowered && targetsParty && validMove
			&& WaypointListMutationPolicy.PARTY_HOST_ACCESS_MESSAGE.equals(rejectionReason);
	}

	static String actionLabel() {
		return SharingAuthService.get().snapshot().paid() ? "Activate party sync" : "Power this party";
	}

	static MembershipOfferButton button(int x, int y, int width, Runnable action) {
		return new MembershipOfferButton(x, y, width, 24, actionLabel(), MembershipOffer.PARTY.accent(), false,
			() -> { if (!com.wwaypoints.client.sharing.SharingAvailability.blocked()) action.run(); })
			.withPowerEffect(true);
	}

	static int height(Font font, int width) {
		return 12 + textHeight(font, TITLE, width - 20) + 4
			+ textHeight(font, DESCRIPTION, width - 20) + 10 + 24 + 10;
	}

	static int buttonY(Font font, int y, int width) {
		return y + height(font, width) - 34;
	}

	static void render(GuiGraphics graphics, Font font, int x, int y, int width) {
		UiStyle.drawPanelContainer(graphics, x, y, width, height(font, width));
		int nextY = drawWrapped(graphics, font, TITLE, x + 10, y + 12, width - 20, UiTheme.TEXT);
		drawWrapped(graphics, font, DESCRIPTION, x + 10, nextY + 4, width - 20, UiTheme.TEXT_MUTED);
	}

	static void renderCompact(GuiGraphics graphics, Font font, int x, int y, int width) {
		UiStyle.drawPanelContainer(graphics, x, y, width, COMPACT_HEIGHT);
		graphics.drawString(font, TITLE, x + 10, y + 7, UiTheme.TEXT, false);
		graphics.drawString(font, DESCRIPTION, x + 10, y + 21, UiTheme.TEXT_MUTED, false);
	}

	private static int textHeight(Font font, String text, int width) {
		return font.split(Component.literal(text), Math.max(1, width)).size() * (font.lineHeight + 2);
	}

	private static int drawWrapped(GuiGraphics graphics, Font font, String text, int x, int y, int width, int color) {
		for (var line : font.split(Component.literal(text), Math.max(1, width))) {
			graphics.drawString(font, line, x, y, color, false);
			y += font.lineHeight + 2;
		}
		return y;
	}
}
