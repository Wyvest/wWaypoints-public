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
 * The body scrolls. A message longer than the panel used to be silently cut off
 * at eight lines, so the only safe message was a short one; now the length a
 * message may be is a question of what somebody will read rather than of what
 * the popup happens to fit.
 *
 * A normal message shows what was written and a single Acknowledge button. An
 * update message shows wording owned by the client, because that text has to
 * stay translatable and must not be a channel for arbitrary server text.
 */
public final class ClientMessageScreen extends ScaledModalScreen {
	private static final int PANEL_WIDTH = 360;
	private static final int PANEL_HEIGHT = 200;
	/** Gap between the title and the body, matching the other popups. */
	private static final int BODY_TOP = 42;
	private static final int LINE_GAP = 2;
	/** Width of the scroll track, drawn only when the body overflows. */
	private static final int TRACK_WIDTH = 3;

	private static final Component UPDATE_TITLE = Component.literal("wWaypoints has been updated");
	private static final Component UPDATE_BODY = Component.literal(
		"Your copy of wWaypoints was out of date. The latest version has been "
			+ "downloaded for you and will apply the next time you launch the game.");

	private final ClientMessage message;
	private final Runnable onDismissed;
	private final MessageBodyScroll scroll = new MessageBodyScroll();
	private List<FormattedCharSequence> lines = List.of();
	private int bodyHeight;

	public ClientMessageScreen(Screen parent, ClientMessage message, Runnable onDismissed) {
		super(parent, title(message), PANEL_WIDTH, PANEL_HEIGHT, 150);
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

	private int lineHeight() { return font.lineHeight + LINE_GAP; }

	@Override
	protected void initModal() {
		int buttonWidth = Math.min(140, panelWidth - padding * 2);
		int buttonTop = panelY + panelHeight - padding - buttonHeight;
		// Reserve the text column for the track so wrapping does not change when
		// a message turns out to be long enough to scroll.
		int textWidth = panelWidth - padding * 2 - TRACK_WIDTH - 4;
		lines = font.split(body(), textWidth);
		bodyHeight = buttonTop - (panelY + BODY_TOP) - padding;
		scroll.measure(lines.size(), Math.max(1, bodyHeight / lineHeight()));
		addModalWidget(new UiButton(
			panelX + panelWidth - padding - buttonWidth,
			buttonTop,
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
		int textY = panelY + BODY_TOP;
		int last = Math.min(lines.size(), scroll.offset() + scroll.visible());
		for (int i = scroll.offset(); i < last; i++) {
			graphics.drawString(font, lines.get(i), textX,
				textY + (i - scroll.offset()) * lineHeight(), UiTheme.TEXT_MUTED, false);
		}
		if (scroll.scrollable()) renderTrack(graphics, textY);
	}

	/**
	 * A plain track and thumb. Two rectangles rather than an icon, so this does
	 * not need an asset and stays crisp at any menu scale.
	 */
	private void renderTrack(GuiGraphics graphics, int textY) {
		int trackX = panelX + panelWidth - padding - TRACK_WIDTH;
		int trackHeight = scroll.visible() * lineHeight();
		graphics.fill(trackX, textY, trackX + TRACK_WIDTH, textY + trackHeight, UiTheme.CONTROL_BG);
		int thumbHeight = Math.max(12, trackHeight * scroll.visible() / Math.max(1, scroll.total()));
		int thumbY = textY + Math.round((trackHeight - thumbHeight) * scroll.progress());
		graphics.fill(trackX, thumbY, trackX + TRACK_WIDTH, thumbY + thumbHeight, UiTheme.PANEL_BORDER_STRONG);
	}

	@Override
	public boolean mouseScrolled(
		double mouseX,
		double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		//? if <1.20.2
		//double deltaX = 0.0;
		//? if >=1.20.2 {
		if (scroll.scrollBy(deltaY)) return true;
		return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
		//?} else {
		/*if (scroll.scrollBy(deltaY)) return true;
		return super.mouseScrolled(mouseX, mouseY, deltaY);
		*///?}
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
