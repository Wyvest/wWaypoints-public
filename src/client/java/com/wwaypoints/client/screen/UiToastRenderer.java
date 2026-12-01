package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Draw-only cards in screen coordinates, using the existing popup chrome and UI assets. */
public final class UiToastRenderer {
	private static final int MARGIN = 6;
	private static final int PADDING = 5;
	private static final int PANEL_WIDTH = 230;
	private static final int PANEL_HEIGHT = 56;
	private static final int ICON_SIZE = 16;
	private static final int ICON_GAP = 8;
	private static final int STRIPE = 2;
	private static final int TITLE_GAP = 3;
	private static final int CARD_GAP = 6;
	private static final int SLIDE = 10;
	private static final float EDGE = 0.12f;
	private static final Map<UiToast.Icon, Identifier> ICONS = new EnumMap<>(UiToast.Icon.class);

	static {
		for (UiToast.Icon icon : UiToast.Icon.values()) ICONS.put(icon, CompatId.of("wwaypoints", icon.asset()));
	}

	private UiToastRenderer() { }

	public static void render(GuiGraphics graphics, int vanillaToastBottom) {
		if (!OneConfigSettingsEntry.enabled()) return;
		Minecraft client = Minecraft.getInstance();
		if (client == null || graphics == null || client.font == null) return;
		render(graphics, client, System.currentTimeMillis(), vanillaToastBottom);
	}

	static void render(GuiGraphics graphics, Minecraft client, long nowMs, int vanillaToastBottom) {
		List<UiToast> notices = UiToast.visible(nowMs);
		if (notices.isEmpty()) return;
		GuiCompat.beginOverlay(graphics);
		int screenWidth = client.getWindow().getGuiScaledWidth();
		int screenHeight = client.getWindow().getGuiScaledHeight();
		int y = stackTop(vanillaToastBottom);
		for (UiToast toast : notices) {
			int contentWidth = contentWidth(screenWidth);
			UiToastTextLayout title = UiToastTextLayout.of(client.font.split(Component.literal(toast.title()), contentWidth), client.font.lineHeight);
			UiToastTextLayout body = UiToastTextLayout.of(client.font.split(Component.literal(toast.text()), contentWidth), client.font.lineHeight);
			int titleHeight = title.height() == 0 ? 0 : title.height() + TITLE_GAP;
			int textHeight = titleHeight + body.height();
			int panelHeight = panelHeight(textHeight);
			if (y + panelHeight > screenHeight - MARGIN) break;
			int panelWidth = panelWidth(screenWidth);
			float progress = toast.progress(nowMs);
			int slide = UiAnimations.all() ? Math.round(SLIDE * (1f - Math.min(1f, progress / EDGE))) : 0;
			int x = screenWidth - panelWidth + slide;
			int alpha = UiAnimations.enabled() ? alphaFor(progress) : 255;
			if (alpha > 0) {
				drawPanel(graphics, x, y, panelWidth, panelHeight, toast.level(), alpha);
				int contentY = y + PADDING + (panelHeight - PADDING * 2 - Math.max(ICON_SIZE, textHeight)) / 2;
				GuiCompat.blit(graphics, ICONS.get(toast.icon()), x + STRIPE + PADDING, contentY,
					0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE, withAlpha(UiTheme.text(), alpha));
				int textX = x + STRIPE + PADDING + ICON_SIZE + ICON_GAP;
				drawLines(graphics, client, title, textX, contentY, withAlpha(UiTheme.text(), alpha));
				drawLines(graphics, client, body, textX, contentY + titleHeight,
					withAlpha(UiTheme.textMuted(), alpha));
			}
			y += panelHeight + CARD_GAP;
		}
	}

	static int contentWidth(int screenWidth) {
		return Math.max(1, panelWidth(screenWidth) - 2 * PADDING - STRIPE - ICON_SIZE - ICON_GAP);
	}

	static int panelWidth(int screenWidth) {
		return Math.max(1, Math.min(PANEL_WIDTH, screenWidth));
	}

	static int panelHeight(int textHeight) {
		return Math.max(PANEL_HEIGHT, Math.max(ICON_SIZE, textHeight) + PADDING * 2);
	}

	static int stackTop(int vanillaToastBottom) {
		return Math.max(0, vanillaToastBottom) + MARGIN;
	}

	private static void drawPanel(GuiGraphics graphics, int x, int y, int width, int height, UiToast.Level level, int alpha) {
		int shadow = UiTheme.popupPanelShadow();
		if (shadow != 0) graphics.fill(x + 2, y + 2, x + width + 2, y + height + 2, withAlpha(shadow, alpha));
		graphics.fill(x, y, x + width, y + height, withAlpha(UiTheme.popupPanelBg(), alpha));
		GuiCompat.renderOutline(graphics, x, y, width, height, withAlpha(UiTheme.panelBorder(), alpha));
		graphics.fill(x, y, x + STRIPE, y + height, withAlpha(stripeFor(level), alpha));
	}

	private static void drawLines(GuiGraphics graphics, Minecraft client, UiToastTextLayout layout,
		int x, int y, int color) {
		for (int i = 0; i < layout.lines().size(); i++) graphics.drawString(client.font, layout.lines().get(i), x, y + layout.offsets().get(i), color, false);
	}

	static int alphaFor(float progress) {
		float visible = 1f;
		if (progress < EDGE) visible = progress / EDGE;
		else if (progress > 1f - EDGE) visible = (1f - progress) / EDGE;
		return Math.round(255f * Math.max(0f, Math.min(1f, visible)));
	}

	private static int stripeFor(UiToast.Level level) {
		return switch (level) {
			case GOOD -> UiTheme.accent();
			case WARN -> 0xFFE8B339;
			case BAD -> 0xFFE8554D;
		};
	}

	static int withAlpha(int argb, int fade) {
		int base = (argb >>> 24) & 0xFF;
		int scaled = base == 0 ? fade : base * fade / 255;
		return (scaled << 24) | (argb & 0x00FFFFFF);
	}
}
