package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Reference-inspired price card and benefits using existing native-size textures. */
final class SendMembershipBenefitsRenderer {
	private static final Identifier[] ICONS = SendMembershipBenefits.BENEFITS.stream()
		.map(benefit -> CompatId.of("wwaypoints", "textures/gui/icons/" + benefit.icon() + ".png"))
		.toArray(Identifier[]::new);

	private SendMembershipBenefitsRenderer() { }

	static void render(GuiGraphics graphics, Font font, MembershipOfferLayout layout, int x, int panelY, int width,
		EarlyAccessPerk earlyAccess) {
		int y = panelY + layout.extra();
		int height = layout.perks() - layout.extra() - MembershipOfferLayout.GAP;
		graphics.fill(x, y, x + width, y + height, 0xFF191C22);
		GuiCompat.renderOutline(graphics, x, y, width, height, UiTheme.controlBorder());
		var pose = GuiCompat.pose(graphics);
		pose.pushMatrix();
		pose.translate(x + 10, y + (height - font.lineHeight * 2) / 2);
		pose.scale(2, 2);
		graphics.drawString(font, PartyMembershipBenefits.PRICE, 0, 0, MembershipOffer.ONE_TIME.accent(), false);
		pose.popMatrix();
		int priceSpace = 10 + font.width(PartyMembershipBenefits.PRICE) * 2 + 8;
		int noteHeight = font.split(Component.literal(SendMembershipBenefits.PRICE_NOTE), width - priceSpace - 10).size()
			* (font.lineHeight + 2);
		MembershipOfferRenderer.wrapped(graphics, font, SendMembershipBenefits.PRICE_NOTE, x + priceSpace,
			y + (height - noteHeight) / 2, width - priceSpace - 10, UiTheme.text(), Integer.MAX_VALUE);
		int nextY = panelY + layout.perks();
		for (int i = 0; i < SendMembershipBenefits.BENEFITS.size(); i++) {
			var benefit = SendMembershipBenefits.BENEFITS.get(i);
			GuiCompat.blit(graphics, ICONS[i], x, nextY, 0, 0, 16, 16, 16, 16, MembershipOffer.ONE_TIME.accent());
			int textX = x + SendMembershipBenefits.ICON_SPACE;
			int textWidth = width - SendMembershipBenefits.ICON_SPACE;
			earlyAccess.render(graphics, font, benefit.title(), textX, nextY, textWidth, UiTheme.text());
			int descriptionY = nextY + font.split(Component.literal(benefit.title()), textWidth).size() * (font.lineHeight + 2) + 2;
			MembershipOfferRenderer.wrapped(graphics, font, benefit.description(), textX, descriptionY, textWidth, UiTheme.textMuted(), Integer.MAX_VALUE);
			nextY += SendMembershipBenefits.rowHeight(benefit, font.lineHeight,
				(text, available) -> font.split(Component.literal(text), available).size());
		}
		MembershipOfferRenderer.wrapped(graphics, font, Component.literal(SendMembershipBenefits.TIER_NOTE)
			.withStyle(net.minecraft.ChatFormatting.ITALIC), x,
			panelY + layout.tierNote(), width, UiTheme.textMuted(), Integer.MAX_VALUE);
		graphics.hLine(x, x + width - 1, panelY + layout.footer() - 10, UiTheme.controlBorder());
	}
}
