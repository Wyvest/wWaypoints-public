package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Price, retained personal power preview, and exactly three benefits. */
final class PartyMembershipBenefitsRenderer {
	private static final Identifier[] ICONS = {icon("nav_waypoints"), icon("sharing_sent"), icon("nav_integrations")};
	private PartyMembershipBenefitsRenderer() { }
	private static Identifier icon(String name) { return CompatId.of("wwaypoints", "textures/gui/icons/" + name + ".png"); }

	static void render(GuiGraphics graphics, Font font, MembershipOfferLayout layout, int x, int panelY, int width,
		EarlyAccessPerk earlyAccess) {
		int y = panelY + layout.extra();
		int height = layout.perks() - layout.extra() - MembershipOfferLayout.GAP;
		graphics.fill(x, y, x + width, y + height, 0xFF191C22);
		GuiCompat.renderOutline(graphics, x, y, width, height, UiTheme.controlBorder());
		var pose = GuiCompat.pose(graphics);
		pose.pushMatrix();
		pose.translate(x + 10, y + 7);
		pose.scale(2, 2);
		graphics.drawString(font, PartyMembershipBenefits.PRICE, 0, 0, MembershipOffer.PARTY.accent(), false);
		pose.popMatrix();
		graphics.drawString(font, "/ month", x + 10 + font.width(PartyMembershipBenefits.PRICE) * 2 + 6,
			y + 7 + font.lineHeight, UiTheme.text(), false);
		graphics.drawString(font, PartyMembershipBenefits.PRICE_NOTE, x + 10, y + 9 + font.lineHeight * 2, UiTheme.textMuted(), false);
		PartyPowerPreview.render(graphics, font, x + width - MembershipOfferLayout.PARTY_VISUAL_WIDTH - 8,
			y + (height - MembershipOfferLayout.PARTY_VISUAL_HEIGHT) / 2,
			PartyPowerPulse.sample(System.currentTimeMillis(), UiAnimations.all()));
		int nextY = panelY + layout.perks();
		for (int i = 0; i < PartyMembershipBenefits.PERKS.size(); i++) {
			String perk = PartyMembershipBenefits.PERKS.get(i);
			int rowHeight = MembershipOfferLayout.perkHeight(perk, font.lineHeight,
				(text, available) -> font.split(Component.literal(text), available).size());
			GuiCompat.blit(graphics, ICONS[i], x, nextY, 0, 0, 16, 16, 16, 16, MembershipOffer.PARTY.accent());
			earlyAccess.render(graphics, font, perk, x + PartyMembershipBenefits.ICON_SPACE,
				nextY + Math.max(0, (16 - font.lineHeight) / 2), width - PartyMembershipBenefits.ICON_SPACE,
				UiTheme.text());
			nextY += rowHeight;
		}
		MembershipOfferRenderer.wrapped(graphics, font, Component.literal(PartyMembershipBenefits.TIER_NOTE)
			.withStyle(net.minecraft.ChatFormatting.ITALIC), x,
			panelY + layout.tierNote(), width, UiTheme.textMuted(), Integer.MAX_VALUE);
	}
}
