package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.SharingCreditService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Explicit authorization of a frozen server quote; uses the existing outlined command buttons. */
final class CreditSendConfirmScreen extends ScaledModalScreen {
	private final SharingCreditService.Plan plan;
	private final Runnable send;

	CreditSendConfirmScreen(Screen parent, SharingCreditService.Plan plan, Runnable send) {
		super(parent, Component.literal("Review Send"), 420, 190, 190);
		this.plan = plan;
		this.send = send;
	}

	@Override protected void initModal() {
		panelHeight = 90 + font.split(Component.literal(plan.confirmation()), panelWidth - padding * 2).size() * (font.lineHeight + 3);
		panelY = (height - panelHeight) / 2;
		int y = panelY + panelHeight - padding - 24;
		addModalWidget(new UiButton(panelX + padding, y, 90, 24, Component.literal("Cancel"), this::closeToParent));
		UiButton confirm = new UiButton(panelX + panelWidth - padding - 150, y, 150, 24,
			Component.literal(plan.retrying() ? "Retry Saved Send" : "Send · " + plan.cost() + " credits"), () -> {
				closeToParent();
				send.run();
			}, true, UiButton.Style.DEFAULT);
		confirm.active = plan.blockedReason().isEmpty();
		addModalWidget(confirm);
	}

	@Override protected int minimumLayoutWidth() { return 444; }
	@Override protected int minimumLayoutHeight() {
		return 114 + font.split(Component.literal(plan.confirmation()), 400).size() * (font.lineHeight + 3);
	}

	@Override protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		var lines = font.split(Component.literal(plan.confirmation()), panelWidth - padding * 2);
		for (int index = 0; index < lines.size(); index++) {
			graphics.drawString(font, lines.get(index), panelX + padding,
				panelY + 42 + index * (font.lineHeight + 3), UiTheme.TEXT, false);
		}
	}
}
