package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.sharing.PartyWarpService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Shared local availability and feedback for the fixed party-warp action. */
final class PartyWarpAction {
	final UiButton button;
	private final Consumer<String> feedback;
	private String disabledReason = "";
	private boolean pending;

	PartyWarpAction(int x, int y, int width, int height, Consumer<String> feedback) {
		this.feedback = feedback;
		button = new UiButton(x, y, width, height, Component.literal("Warp"), this::request, true)
			.withLeadingIcon(PartyPowerActionVisuals.BOLT).withSharingGate();
		update();
	}

	void update() {
		disabledReason = com.wwaypoints.client.sharing.SharingAvailability.blocked()
			? com.wwaypoints.client.sharing.SharingAvailability.hint()
			: pending ? "Requesting party warp…" : PartyWarpService.get().disabledReason();
		button.active = disabledReason.isEmpty();
	}

	private void request() {
		update();
		if (!button.active) return;
		pending = true;
		update();
		PartyWarpService.get().request(result -> {
			pending = false;
			feedback.accept(result.successful() ? result.value() : result.error());
			update();
		});
	}

	boolean renderTooltip(GuiGraphics graphics, int mouseX, int mouseY, int tooltipX, int tooltipY) {
		// Disabled widgets may exclude themselves from isMouseOver on older targets.
		if (!WidgetVisibility.get(button) || mouseX < button.getX() || mouseX >= button.getX() + button.getWidth()
			|| mouseY < button.getY() || mouseY >= button.getY() + button.getHeight()) return false;
		GuiCompat.tooltip(graphics, Component.literal(disabledReason.isEmpty()
			? "Warp party to leader's lobby." : disabledReason), tooltipX, tooltipY);
		return true;
	}
}
