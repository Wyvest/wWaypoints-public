package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class HoldToConfirmTextureButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final Runnable onConfirm;
	private final ResourceLocation icon;
	private final long holdMs;
	private boolean holding;
	private boolean confirmedDuringHold;
	private long holdStartedAtMs;

	HoldToConfirmTextureButton(int x, int y, int width, int height, Component message, ResourceLocation icon, long holdMs, Runnable onConfirm) {
		super(x, y, width, height, message != null ? message : Component.empty());
		this.icon = icon;
		this.holdMs = Math.max(1L, holdMs);
		this.onConfirm = onConfirm;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			holding = true;
			confirmedDuringHold = false;
			holdStartedAtMs = System.currentTimeMillis();
			Minecraft mc = Minecraft.getInstance();
			if (mc != null) {
				playDownSound(mc.getSoundManager());
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) {
			holding = false;
			confirmedDuringHold = false;
			holdStartedAtMs = 0L;
		}
		return super.mouseReleased(event);
	}

	@Override
	public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();
		boolean hovered = isHovered;
		if (holding && (!active || !visible || !hovered)) {
			holding = false;
			confirmedDuringHold = false;
			holdStartedAtMs = 0L;
		}

		float progress = 0.0F;
		if (holding && holdStartedAtMs > 0L) {
			progress = Mth.clamp((System.currentTimeMillis() - holdStartedAtMs) / (float)holdMs, 0.0F, 1.0F);
			if (progress >= 1.0F && !confirmedDuringHold) {
				confirmedDuringHold = true;
				holding = false;
				holdStartedAtMs = 0L;
				if (onConfirm != null) {
					onConfirm.run();
				}
			}
		}

		int bg;
		int border;
		if (!active) {
			bg = 0x40382D2D;
			border = 0x507A5555;
		} else if (holding) {
			bg = 0xA05A2020;
			border = 0xCCFF6B6B;
		} else if (hovered) {
			bg = 0x8C4A2424;
			border = 0x80FF6B6B;
		} else {
			bg = 0x7A3A2020;
			border = 0x40FF6B6B;
		}

		g.fill(x, y, x + w, y + h, bg);
		if (holding && progress > 0.0F) {
			int fillW = Math.max(1, Math.round(w * progress));
			g.fill(x, y, x + fillW, y + h, 0x805F1010);
		}
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, border);
		g.hLine(x + 1, x + w - 2, y + 1, 0x16FFFFFF);

		Minecraft mc = Minecraft.getInstance();
		Font font = mc != null ? mc.font : null;
		if (font == null) {
			return;
		}
		String label = holding ? "Hold to confirm" : getMessage().getString();
		int iconSize = 16;
		int gap = 5;
		int textW = font.width(label);
		int maxTextW = Math.max(0, w - iconSize - gap - 14);
		String ellipsis = "...";
		if (textW > maxTextW && maxTextW > font.width(ellipsis)) {
			label = font.plainSubstrByWidth(label, maxTextW - font.width(ellipsis)) + ellipsis;
			textW = font.width(label);
		}
		int totalW = iconSize + gap + textW;
		int iconX = x + Math.max(5, (w - totalW) / 2);
		int iconY = y + (h - iconSize) / 2;
		int tint = active ? 0xFFFFD6D6 : 0xFF9C7A7A;
		com.wwaypoints.client.compat.GuiCompat.blit(g, icon, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, tint);
		int textColor = active ? 0xFFFFFFFF : 0xFF9C7A7A;
		int textY = y + Math.max(0, (h - font.lineHeight) / 2) + 1;
		g.drawString(font, Component.literal(label), iconX + iconSize + gap, textY, textColor, false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		out.add(NarratedElementType.TITLE, getMessage());
		out.add(NarratedElementType.USAGE, Component.literal("Hold for three seconds to confirm."));
	}
}
