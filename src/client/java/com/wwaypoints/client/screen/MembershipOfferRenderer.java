package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** One benefit and one access rule; account feedback replaces context instead of adding another section. */
final class MembershipOfferRenderer {
	private MembershipOfferRenderer() { }

	static void render(GuiGraphics graphics, Font font, MembershipOffer offer, MembershipOfferLayout layout,
		int panelX, int panelY, String status, boolean ready, EarlyAccessPerk earlyAccess) {
		int x = panelX + MembershipOfferLayout.PADDING;
		int w = MembershipOfferLayout.WIDTH - MembershipOfferLayout.PADDING * 2;
		int titleWidth = MembershipOfferLayout.titleWidth(offer);
		int textHeight = font.split(Component.literal(offer.title), titleWidth / 2).size() * (font.lineHeight + 2) * 2;
		int titleY = panelY + layout.title() + (layout.rule() - layout.title() - MembershipOfferLayout.GAP - textHeight) / 2;
		var pose = GuiCompat.pose(graphics);
		pose.pushMatrix();
		pose.translate(x, titleY);
		pose.scale(2, 2);
		wrapped(graphics, font, offer.title, 0, 0, titleWidth / 2, UiTheme.text(), Integer.MAX_VALUE);
		pose.popMatrix();
		wrapped(graphics, font, offer.rule, x, panelY + layout.rule(), w, UiTheme.text(), Integer.MAX_VALUE);
		if (offer == MembershipOffer.PARTY) PartyMembershipBenefitsRenderer.render(graphics, font, layout, x, panelY, w, earlyAccess);
		else if (offer.oneTime()) SendMembershipBenefitsRenderer.render(graphics, font, layout, x, panelY, w, earlyAccess);
		else if (offer.showsBenefitGrid()) GeneralMembershipBenefitsRenderer.render(graphics, font, layout, x, panelY, w, earlyAccess);
		else earlyAccess.render(graphics, font, MembershipOfferLayout.EXTRA, x, panelY + layout.extra(), w, UiTheme.textMuted());
		wrapped(graphics, font, status, x, panelY + layout.status(), w,
			ready ? offer.accent() : UiTheme.textMuted(), MembershipOfferLayout.STATUS_LINES);
		if (!offer.oneTime() && !offer.showsBenefitGrid()) wrapped(graphics, font, ready ? "Nothing is sent automatically." : offer == MembershipOffer.PARTY
			? PartyMembershipBenefits.BILLING : MembershipOfferLayout.BILLING,
			x, panelY + layout.billing(), w, UiTheme.textMuted(), Integer.MAX_VALUE);
	}

	static void wrapped(GuiGraphics graphics, Font font, String text, int x, int y, int width, int color, int maxLines) {
		wrapped(graphics, font, Component.literal(text), x, y, width, color, maxLines);
	}

	static void wrapped(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color, int maxLines) {
		var lines = font.split(text, width);
		for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
			graphics.drawString(font, lines.get(i), x, y + i * (font.lineHeight + 2), color, false);
		}
	}
}
