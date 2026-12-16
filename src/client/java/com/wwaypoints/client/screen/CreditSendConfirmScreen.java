package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.SharingCreditService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

/** Explicit authorization of a frozen server quote. */
final class CreditSendConfirmScreen extends ScaledModalScreen {
	private final SharingCreditService.Plan plan;
	private final Runnable send;

	CreditSendConfirmScreen(Screen parent, SharingCreditService.Plan plan, Runnable send) {
		super(parent, Component.literal(plan.retrying() ? "Retry Send" : "Confirm Credit Spend"), 360, 190, 190);
		this.plan = plan;
		this.send = send;
	}

	/** Read by the OneClient-native confirmation window. */
	SharingCreditService.Plan plan() { return plan; }
	Runnable send() { return send; }

	private List<String> details() {
		if (plan.retrying()) return List.of(plan.confirmation());
		List<String> lines = new ArrayList<>();
		lines.add("Send to " + plan.size() + (plan.size() == 1 ? " player" : " players"));
		lines.add("Your balance: " + plan.balance() + " credits");
		if (plan.blockedReason().isEmpty()) lines.add("After sending: " + (plan.balance() - plan.cost()) + " credits");
		if (!plan.expiry().isBlank()) lines.add(plan.expiry());
		if (!plan.blockedReason().isBlank()) lines.add(plan.blockedReason());
		return lines;
	}

	private int contentHeight(int width) {
		return details().stream().mapToInt(text -> font.split(Component.literal(text), width).size()
			* (font.lineHeight + 3) + 6).sum();
	}

	@Override public void tick() {
		super.tick();
        if (com.wwaypoints.client.sharing.SharingAvailability.outdated()) return;
		com.wwaypoints.client.sharing.SharingOfferService.get().refresh();
		if (!com.wwaypoints.client.sharing.SharingCreditPolicy.enabled()) closeToParent();
	}

	@Override protected void initModal() {
        if (SharingUnavailableUi.buildIfBlocked(this, "Send", "This confirmation cannot start a send while sharing is disabled.")) return;
		panelHeight = 104 + contentHeight(panelWidth - padding * 2);
		panelY = (height - panelHeight) / 2;
		int y = panelY + panelHeight - padding - 24;
		addModalWidget(new UiButton(panelX + padding, y, 90, 24, Component.literal("Cancel"), this::closeToParent));
		UiButton confirm = new UiButton(panelX + panelWidth - padding - 170, y, 170, 24,
			Component.literal(plan.retrying() ? "Retry Saved Send" : "Spend " + plan.cost() + " credits & send"), () -> {
				if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
				closeToParent();
				send.run();
			}, true, UiButton.Style.DEFAULT).withSharingGate();
		confirm.active = plan.blockedReason().isEmpty();
		addModalWidget(confirm);
		addModalWidget(UiDialogClose.button(panelX + panelWidth, panelY, PANEL_HEADER_HEIGHT, this::closeToParent));
	}

	@Override protected int minimumLayoutWidth() { return 384; }
	@Override protected int minimumLayoutHeight() { return SharingUnavailableUi.minimumHeight(128 + contentHeight(340)); }

	@Override protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (SharingUnavailableUi.renderIfBlocked(this, graphics)) return;
		int x = panelX + padding;
		int y = panelY + 38;
		graphics.drawString(font, (plan.retrying() ? "Up to " : "Total cost: ") + plan.cost() + " credits",
			x, y, UiTheme.TEXT, false);
		y += 24;
		for (String detail : details()) {
			for (var line : font.split(Component.literal(detail), panelWidth - padding * 2)) {
				graphics.drawString(font, line, x, y, UiTheme.TEXT_MUTED, false);
				y += font.lineHeight + 3;
			}
			y += 6;
		}
	}
}
