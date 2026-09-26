package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Draws the current toast in the top-right corner.
 *
 * Draw-only by design. There is no mouseClicked, no widget, no focus and no
 * screen: this is called from render paths that are already in progress, so it
 * cannot intercept a click or a key even accidentally, and gameplay carries on
 * underneath untouched.
 *
 * The panel chrome deliberately matches ScaledModalScreen, so a notice looks
 * like part of the mod rather than a vanilla toast.
 */
public final class UiToastRenderer {
	private static final int MARGIN = 6;
	private static final int PADDING = 8;
	private static final int MAX_WIDTH = 190;
	private static final int STRIPE = 2;
	private static final int LINE_GAP = 2;
	/** How far the toast slides in from the right, in pixels. */
	private static final int SLIDE = 10;
	/** Fraction of the lifetime spent sliding in, and again fading out. */
	private static final float EDGE = 0.12f;

	private UiToastRenderer() { }

	public static void render(GuiGraphics graphics) {
		Minecraft client = Minecraft.getInstance();
		if (client == null || graphics == null) return;
		render(graphics, client, System.currentTimeMillis());
	}

	static void render(GuiGraphics graphics, Minecraft client, long nowMs) {
		UiToast toast = UiToast.current(nowMs);
		if (toast == null) return;
		var font = client.font;
		if (font == null) return;

		List<FormattedCharSequence> lines = font.split(Component.literal(toast.text()), MAX_WIDTH);
		if (lines.isEmpty()) return;

		int textWidth = 0;
		for (FormattedCharSequence line : lines) textWidth = Math.max(textWidth, font.width(line));
		int lineHeight = font.lineHeight + LINE_GAP;
		int panelWidth = Math.min(MAX_WIDTH, textWidth) + PADDING * 2 + STRIPE;
		int panelHeight = lines.size() * lineHeight - LINE_GAP + PADDING * 2;

		int screenWidth = client.getWindow().getGuiScaledWidth();
		float progress = toast.progress(nowMs);
		int slide = (int) Math.round(SLIDE * (1f - Math.min(1f, progress / EDGE)));
		int x = screenWidth - MARGIN - panelWidth + slide;
		int y = MARGIN;

		int alpha = alphaFor(progress);
		if (alpha <= 0) return;

		graphics.fill(x + 2, y + 2, x + panelWidth + 2, y + panelHeight + 2, withAlpha(UiTheme.POPUP_PANEL_SHADOW, alpha));
		graphics.fill(x, y, x + panelWidth, y + panelHeight, withAlpha(UiTheme.POPUP_PANEL_BG, alpha));
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, panelWidth, panelHeight,
			withAlpha(UiTheme.PANEL_BORDER, alpha));
		// A coloured edge carries the severity without needing an icon asset.
		graphics.fill(x, y, x + STRIPE, y + panelHeight, withAlpha(stripeFor(toast.level()), alpha));

		int textColour = withAlpha(toast.level() == UiToast.Level.BAD ? UiTheme.TEXT : UiTheme.TEXT_MUTED, alpha);
		int textX = x + STRIPE + PADDING;
		int textY = y + PADDING;
		for (int i = 0; i < lines.size(); i++) {
			graphics.drawString(client.font, lines.get(i), textX, textY + i * lineHeight, textColour, false);
		}
	}

	/** Opaque through the middle of the lifetime, fading at both ends. */
	static int alphaFor(float progress) {
		float visible = 1f;
		if (progress < EDGE) visible = progress / EDGE;
		else if (progress > 1f - EDGE) visible = (1f - progress) / EDGE;
		return (int) Math.round(255.0 * Math.max(0f, Math.min(1f, visible)));
	}

	private static int stripeFor(UiToast.Level level) {
		return switch (level) {
			case GOOD -> UiTheme.ACCENT;
			case WARN -> 0xFFE8B339;
			case BAD -> 0xFFE8554D;
		};
	}

	/** Scales a packed ARGB colour's alpha by the fade, preserving its own. */
	static int withAlpha(int argb, int fade) {
		int base = (argb >>> 24) & 0xFF;
		int scaled = base == 0 ? fade : base * fade / 255;
		return (scaled << 24) | (argb & 0x00FFFFFF);
	}
}
