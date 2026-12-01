package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Conversion-focused overview rendered with the existing 16-pixel sharing assets. */
final class GeneralMembershipBenefitsRenderer {
	private static final Identifier[] ICONS = GeneralMembershipBenefits.BENEFITS.stream()
		.map(benefit -> CompatId.of("wwaypoints", "textures/gui/icons/" + benefit.icon() + ".png"))
		.toArray(Identifier[]::new);

	private GeneralMembershipBenefitsRenderer() { }

	static void render(GuiGraphics graphics, Font font, MembershipOfferLayout layout, int x, int panelY, int width,
		EarlyAccessPerk earlyAccess) {
		int y = panelY + layout.extra();
		int height = layout.perks() - layout.extra() - MembershipOfferLayout.GAP;
		card(graphics, x, y, width, height);
		var pose = GuiCompat.pose(graphics);
		pose.pushMatrix();
		pose.translate(x + 10, y + (height - font.lineHeight * 2) / 2);
		pose.scale(2, 2);
		graphics.drawString(font, PartyMembershipBenefits.PRICE, 0, 0, MembershipOffer.GENERAL.accent(), false);
		pose.popMatrix();
		int priceSpace = 10 + font.width(PartyMembershipBenefits.PRICE) * 2 + 8;
		int noteWidth = width - priceSpace - 10;
		int noteHeight = font.split(Component.literal(GeneralMembershipBenefits.PRICE_NOTE), noteWidth).size() * (font.lineHeight + 2);
		MembershipOfferRenderer.wrapped(graphics, font, GeneralMembershipBenefits.PRICE_NOTE, x + priceSpace,
			y + (height - noteHeight) / 2, noteWidth, UiTheme.text(), Integer.MAX_VALUE);
		int nextY = panelY + layout.perks();
		int cardWidth = GeneralMembershipBenefits.cardWidth();
		for (int row = 0; row < 2; row++) {
			int rowHeight = GeneralMembershipBenefits.rowHeight(row, font.lineHeight,
				(text, available) -> font.split(Component.literal(text), available).size());
			for (int column = 0; column < 2; column++) {
				int index = row * 2 + column;
				var benefit = GeneralMembershipBenefits.BENEFITS.get(index);
				int cardX = x + column * (cardWidth + GeneralMembershipBenefits.CARD_GAP);
				card(graphics, cardX, nextY, cardWidth, rowHeight);
				int textX = cardX + GeneralMembershipBenefits.CARD_PADDING;
				int textWidth = cardWidth - GeneralMembershipBenefits.CARD_PADDING * 2;
				int iconY = nextY + GeneralMembershipBenefits.CARD_PADDING;
				GuiCompat.blit(graphics, ICONS[index], textX, iconY, 0, 0, 16, 16, 16, 16, MembershipOffer.GENERAL.accent());
				int titleY = iconY + GeneralMembershipBenefits.ICON_SIZE + 8;
				earlyAccess.render(graphics, font, benefit.title(), textX, titleY, textWidth, UiTheme.text());
				int descriptionY = titleY + font.split(Component.literal(benefit.title()), textWidth).size() * (font.lineHeight + 2) + 2;
				MembershipOfferRenderer.wrapped(graphics, font, benefit.description(), textX, descriptionY, textWidth, UiTheme.textMuted(), Integer.MAX_VALUE);
			}
			nextY += rowHeight + GeneralMembershipBenefits.CARD_GAP;
		}
		MembershipOfferRenderer.wrapped(graphics, font, Component.literal(GeneralMembershipBenefits.TIER_NOTE)
			.withStyle(net.minecraft.ChatFormatting.ITALIC), x,
			panelY + layout.tierNote(), width, UiTheme.textMuted(), Integer.MAX_VALUE);
		graphics.hLine(x, x + width - 1, panelY + layout.footer() - 10, UiTheme.controlBorder());
	}

	private static void card(GuiGraphics graphics, int x, int y, int width, int height) {
		graphics.fill(x, y, x + width, y + height, 0xFF191C22);
		GuiCompat.renderOutline(graphics, x, y, width, height, UiTheme.controlBorder());
	}
}
