package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatAbstractWidget;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Outlined actions and understated links, with a shared bolt treatment for party power. */
final class MembershipOfferButton extends CompatAbstractWidget {
	private final Runnable action;
	private final int accent;
	private final boolean link;
	private boolean powerEffect;
	private boolean accentTreatment;
	private float hoverProgress;
	private long lastFrameNanos;
	private long pressedUntil;
	private boolean rightAligned;

	MembershipOfferButton(int x, int y, int width, int height, String label, int accent,
		boolean link, Runnable action) {
		super(x, y, width, height, Component.literal(label));
		this.action = action;
		this.accent = accent;
		this.link = link;
	}

	MembershipOfferButton withPowerEffect(boolean enabled) {
		powerEffect = enabled;
		return this;
	}

	MembershipOfferButton withAccentTreatment(boolean enabled) {
		accentTreatment = enabled;
		return this;
	}

	MembershipOfferButton withLinkAlignment(boolean alignRight) {
		rightAligned = alignRight;
		return this;
	}

	@Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (active && visible && event != null && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			pressedUntil = System.currentTimeMillis() + 140L;
			action.run();
			return true;
		}
		return false;
	}

	@Override public boolean keyPressed(KeyEvent event) {
		if (active && visible && isFocused() && event != null && (event.key() == GLFW.GLFW_KEY_ENTER
			|| event.key() == GLFW.GLFW_KEY_KP_ENTER || event.key() == GLFW.GLFW_KEY_SPACE)) {
			pressedUntil = System.currentTimeMillis() + 140L;
			action.run();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		var font = Minecraft.getInstance().font;
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		boolean highlighted = active && (isHovered || isFocused());
		long now = System.nanoTime();
		float elapsed = lastFrameNanos == 0 ? 0 : Math.min(0.05F, (now - lastFrameNanos) / 1_000_000_000F);
		lastFrameNanos = now;
		float target = highlighted ? 1 : 0;
		hoverProgress = !UiAnimations.all() || !active ? target
			: highlighted ? Math.min(1, hoverProgress + elapsed / 0.16F) : Math.max(0, hoverProgress - elapsed / 0.12F);
		float hover = UiAnimations.easeOutCubic(hoverProgress);
		boolean pressed = active && System.currentTimeMillis() < pressedUntil;
		boolean powered = powerEffect && !link;
		if (accentTreatment && active && !link) {
			// Keep the hit area fixed while the visual surface lifts by one native pixel.
			y += pressed ? 1 : UiAnimations.all() ? -Math.round(hover) : 0;
			renderAccentSurface(graphics, x, y, w, h, hover, pressed);
		} else if (powered && active) {
			PartyPowerActionVisuals.background(graphics, x, y, w, h, highlighted,
				PartyPowerPulse.sample(System.currentTimeMillis(), UiAnimations.all()));
		} else if (!link) {
			graphics.fill(x, y, x + w, y + h, 0xFF151A20);
			graphics.fill(x, y, x + w, y + h, (accent & 0xFFFFFF) | (highlighted ? 0x38000000 : 0x18000000));
		}
		if (!((powered || accentTreatment) && active) && (!link || isFocused())) GuiCompat.renderOutline(graphics, x, y, w, h,
			active ? accent : UiTheme.controlBorder());
		int iconSpace = powered ? PartyPowerActionVisuals.ICON_WIDTH + PartyPowerActionVisuals.ICON_GAP : 0;
		String label = font.plainSubstrByWidth(getMessage().getString(), Math.max(0, w - 20 - iconSpace));
		int contentX = x + (w - font.width(label) - iconSpace) / 2;
		if (link && rightAligned) contentX = x + w - font.width(label);
		if (powered) PartyPowerActionVisuals.bolt(graphics, contentX, y + (h - PartyPowerActionVisuals.ICON_WIDTH) / 2,
			active ? highlighted ? 0xFFFFF0BC : accent : UiTheme.textSubtle());
		contentX += iconSpace;
		int color = active ? (link ? accent : UiTheme.text()) : UiTheme.textSubtle();
		if (link && highlighted) color = UiTheme.text();
		int textY = y + (h - font.lineHeight) / 2;
		graphics.drawString(font, label, contentX, textY, color, false);
		if (link && highlighted) {
			int underlineWidth = Math.round(font.width(label) * hover);
			int underlineX = contentX + (rightAligned ? font.width(label) - underlineWidth : (font.width(label) - underlineWidth) / 2);
			if (underlineWidth > 0) graphics.hLine(underlineX, underlineX + underlineWidth - 1, textY + font.lineHeight + 1, color);
		}
	}

	private void renderAccentSurface(GuiGraphics graphics, int x, int y, int width, int height, float hover, boolean pressed) {
		int rgb = accent & 0xFFFFFF;
		for (int distance = 3; distance >= 1; distance--) {
			int alpha = Math.round(hover * 46 / (distance * distance));
			if (alpha > 0) GuiCompat.renderOutline(graphics, x - distance, y - distance,
				width + distance * 2, height + distance * 2, (alpha << 24) | rgb);
		}
		graphics.fill(x, y, x + width, y + height, 0xFF111B20);
		for (int row = 1; row < height - 1; row++) {
			int alpha = 24 + (height - row) * 36 / height + Math.round(hover * 42);
			graphics.fill(x + 1, y + row, x + width - 1, y + row + 1, (alpha << 24) | rgb);
		}
		if (pressed) graphics.fill(x, y, x + width, y + height, 0x38000000);
		GuiCompat.renderOutline(graphics, x, y, width, height, accent);
		graphics.hLine(x + 1, x + width - 2, y + 1, ((32 + Math.round(hover * 45)) << 24) | rgb);
		graphics.hLine(x + 1, x + width - 2, y + height - 2, 0x55000000);
	}

	@Override protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}
}
