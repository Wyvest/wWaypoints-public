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
	private static final int TRACK_WIDTH = 4;
	/** Extra grab width, so the thumb is not a three-pixel target. */
	private static final int TRACK_HIT_PADDING = 4;
	private static final int MIN_THUMB_HEIGHT = 14;

	private static final Component UPDATE_TITLE = Component.literal("wWaypoints update available");
	private static final Component UPDATE_BODY = Component.literal(
		"A newer version of wWaypoints is available. Download the update from Modrinth, "
			+ "then restart Minecraft to use it.");

	private final ClientMessage message;
	private final Runnable onDismissed;
	private final MessageBodyScroll scroll = new MessageBodyScroll();
	private List<FormattedCharSequence> lines = List.of();
	private int bodyHeight;
	private boolean draggingThumb;
	/** Set once the player answers, so closing afterwards is not a deferral. */
	private boolean acknowledged;
	/** Where inside the thumb the drag started, so it does not jump on grab. */
	private double thumbGrabOffset;

	public ClientMessageScreen(Screen parent, ClientMessage message, Runnable onDismissed) {
		super(parent, title(message), PANEL_WIDTH, PANEL_HEIGHT, 150);
		this.message = message;
		this.onDismissed = onDismissed;
	}

	/** Read by the OneClient-native window that replaces this screen. */
	ClientMessage message() { return message; }
	Runnable onDismissed() { return onDismissed; }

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
		if (message.kind() == ClientMessage.Kind.UPDATE) buttonWidth = Math.min(buttonWidth, (panelWidth - padding * 2 - 8) / 2);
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
		if (message.kind() == ClientMessage.Kind.UPDATE) addModalWidget(new UiButton(
			panelX + padding, buttonTop, Math.min(116, buttonWidth), buttonHeight, Component.literal("Get update"), SharingUnavailableUi::openUpdate));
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

	private int trackX() { return panelX + panelWidth - padding - TRACK_WIDTH; }

	private int trackTop() { return panelY + BODY_TOP; }

	private int trackHeight() { return scroll.visible() * lineHeight(); }

	/**
	 * Thumb geometry from the shared viewport arithmetic, so this scrollbar
	 * behaves like the ones in the icon picker and the other list screens rather
	 * than being a second implementation that drifts.
	 */
	private UiListViewport.ScrollbarThumb thumb() {
		int line = lineHeight();
		return UiListViewport.scrollbarThumb(trackTop(), trackHeight(),
			scroll.viewportPixels(line), scroll.contentPixels(line), scroll.offsetPixels(line), MIN_THUMB_HEIGHT);
	}

	/**
	 * A plain track and thumb. Two rectangles rather than an icon, so this does
	 * not need an asset and stays crisp at any menu scale.
	 */
	private void renderTrack(GuiGraphics graphics, int textY) {
		UiListViewport.ScrollbarThumb thumb = thumb();
		if (thumb == null) return;
		int x = trackX();
		graphics.fill(x, textY, x + TRACK_WIDTH, textY + trackHeight(), UiTheme.CONTROL_BG);
		int colour = draggingThumb ? UiTheme.ACCENT : UiTheme.PANEL_BORDER_STRONG;
		graphics.fill(x, thumb.y(), x + TRACK_WIDTH, thumb.y() + thumb.height(), colour);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && event.button() == 0 && scroll.scrollable()) {
			net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(
				event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
			UiListViewport.ScrollbarThumb thumb = thumb();
			if (thumb != null && UiListViewport.scrollbarTrackContains(scaled.x(), scaled.y(), trackX(), trackTop(), trackHeight(), TRACK_HIT_PADDING)) {
				if (scaled.y() >= thumb.y() && scaled.y() <= thumb.y() + thumb.height()) {
					// Grabbing the thumb keeps the text where it is; the offset
					// stops it snapping so the grab point sits at the top.
					draggingThumb = true;
					thumbGrabOffset = scaled.y() - thumb.y();
				} else {
					// Clicking the track jumps to that position, centred on the
					// thumb, which is what every other scrollbar does.
					draggingThumb = true;
					thumbGrabOffset = thumb.height() / 2.0;
					dragTo(scaled.y(), thumb.height());
				}
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event != null && event.button() == 0 && draggingThumb) {
			UiListViewport.ScrollbarThumb thumb = thumb();
			if (thumb != null) {
				dragTo(event.y() / screenScale, thumb.height());
				return true;
			}
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0 && draggingThumb) {
			draggingThumb = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	private void dragTo(double mouseY, int thumbHeight) {
		int line = lineHeight();
		double maxScroll = UiListViewport.scrollbarMaxScroll(scroll.viewportPixels(line), scroll.contentPixels(line));
		double pixels = UiListViewport.scrollForScrollbarThumb(
			mouseY - thumbGrabOffset, trackTop(), trackHeight(), thumbHeight, maxScroll);
		scroll.offsetFromPixels(pixels, line);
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
		return enterAcknowledges(getFocused());
	}

	/** A focused button handles Enter itself, so Get update opens the download page. */
	static boolean enterAcknowledges(net.minecraft.client.gui.components.events.GuiEventListener focused) {
		return !(focused instanceof UiButton button && button.active);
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
		acknowledged = true;
		ClientMessageService.get().acknowledge(message);
		if (onDismissed != null) onDismissed.run();
		closeToParent();
	}

	/**
	 * Closing without answering defers the message rather than leaving it queued.
	 *
	 * This covers every way the popup can go away unanswered, Escape and being
	 * replaced by another screen alike. Leaving it queued meant the prompt put it
	 * straight back up a second later, so the popup could not be closed at all.
	 */
	@Override
	public void removed() {
		super.removed();
		if (!acknowledged) ClientMessageService.get().defer(message);
		if (onDismissed != null) onDismissed.run();
	}
}
