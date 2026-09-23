package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.ClientMessage;
import com.wwaypoints.client.sharing.ClientMessageService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * The popup shown for an operator message.
 *
 * Built on the same ScaledModalScreen the settings popups use, so it inherits
 * the menu scale, the panel chrome and the button style rather than introducing
 * a second look for a screen players see rarely and unexpectedly.
 *
 * A normal message shows what was written and a single Acknowledge button. An
 * update message shows wording owned by the client, because that text has to
 * stay translatable and must not be a channel for arbitrary server text.
 */
public final class ClientMessageScreen extends ScaledModalScreen {
	private static final int PANEL_WIDTH = 360;
	private static final int PANEL_HEIGHT = 190;
	private static final int MAX_LINES = 8;

	private static final Component UPDATE_TITLE = Component.literal("wWaypoints has been updated");
	private static final Component UPDATE_BODY = Component.literal(
		"Your copy of wWaypoints was out of date. The latest version has been "
			+ "downloaded for you and will apply the next time you launch the game.");

	private final ClientMessage message;
	private final Runnable onDismissed;
	private List<FormattedCharSequence> lines = List.of();

	public ClientMessageScreen(Screen parent, ClientMessage message, Runnable onDismissed) {
		super(parent, title(message), PANEL_WIDTH, PANEL_HEIGHT, 140);
		this.message = message;
		this.onDismissed = onDismissed;
	}

	private static Component title(ClientMessage message) {
		if (message == null) return Component.empty();
		return message.kind() == ClientMessage.Kind.UPDATE ? UPDATE_TITLE : MessageMarkdown.render(message.title());
	}

	private Component body() {
		// Operator text is written in a dashboard field, so it supports the small
		// Markdown subset MessageMarkdown accepts. The update wording is ours and
		// is already a component.
		return message.kind() == ClientMessage.Kind.UPDATE ? UPDATE_BODY : MessageMarkdown.render(message.body());
	}

	@Override
	protected void initModal() {
		lines = font.split(body(), panelWidth - padding * 2);
		int buttonWidth = Math.min(140, panelWidth - padding * 2);
		addModalWidget(new UiButton(
			panelX + panelWidth - padding - buttonWidth,
			panelY + panelHeight - padding - buttonHeight,
			buttonWidth,
			buttonHeight,
			Component.literal("Acknowledge"),
			this::dismiss,
			false,
			UiButton.Style.PRIMARY
		));
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int textX = panelX + padding;
		int textY = panelY + 42;
		for (int i = 0; i < Math.min(lines.size(), MAX_LINES); i++) {
			graphics.drawString(font, lines.get(i), textX, textY + i * (font.lineHeight + 2), UiTheme.TEXT_MUTED, false);
		}
	}

	@Override
	protected boolean submitOnEnter() {
		return true;
	}

	@Override
	protected void submitModal() {
		dismiss();
	}

	/**
	 * Only the button and Enter acknowledge.
	 *
	 * Escape closes the popup without recording anything, so the message returns
	 * on the next launch. That is the honest reading of an "Acknowledge" button:
	 * dismissing something unread is not the same as having answered it, and the
	 * player is never blocked from playing either way.
	 */
	private void dismiss() {
		ClientMessageService.get().acknowledge(message);
		if (onDismissed != null) onDismissed.run();
		closeToParent();
	}
}
