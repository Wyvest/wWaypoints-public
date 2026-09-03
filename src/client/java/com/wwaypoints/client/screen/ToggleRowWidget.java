package com.wwaypoints.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.BooleanSupplier;

final class ToggleRowWidget extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private static final int LABEL_LEFT_PADDING = 10;
	private static final int ICON_SIZE = 16;
	private static final int ICON_TEXT_GAP = 7;
	private static final int LABEL_SWITCH_GAP = 8;
	private static final int SWITCH_RIGHT_PADDING = 8;
	private static final int SWITCH_WIDTH = 30;

	@FunctionalInterface
	interface IconRenderer {
		void render(GuiGraphics guiGraphics, int x, int y, int size, boolean active);
	}

	private final String label;
	private final BooleanSupplier isEnabled;
	private final Runnable onToggle;
	private final IconRenderer iconRenderer;
	private boolean pressedVisual;
	private boolean animInit;
	private float onVisualRaw;
	private float pressVisualRaw;
	private long lastAnimMs;
	private Integer switchRightEdge;

	ToggleRowWidget(int x, int y, int width, int height, String label, BooleanSupplier isEnabled, Runnable onToggle) {
		this(x, y, width, height, label, isEnabled, onToggle, null);
	}

	ToggleRowWidget(
		int x,
		int y,
		int width,
		int height,
		String label,
		BooleanSupplier isEnabled,
		Runnable onToggle,
		IconRenderer iconRenderer
	) {
		super(x, y, width, height, Component.empty());
		this.label = label != null ? label : "";
		this.isEnabled = isEnabled != null ? isEnabled : () -> false;
		this.onToggle = onToggle;
		this.iconRenderer = iconRenderer;
	}

	static int minimumWidthForFullLabel(String label, boolean withIcon) {
		var font = Minecraft.getInstance().font;
		int textWidth = font.width(label != null ? label : "");
		int iconWidth = withIcon ? ICON_SIZE + ICON_TEXT_GAP : 0;
		return LABEL_LEFT_PADDING + iconWidth + textWidth + LABEL_SWITCH_GAP + SWITCH_RIGHT_PADDING + SWITCH_WIDTH + SWITCH_RIGHT_PADDING;
	}

	void setSwitchRightEdge(int switchRightEdge) {
		this.switchRightEdge = switchRightEdge;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			pressedVisual = true;
			pressVisualRaw = 1.0f;
			if (onToggle != null) {
				onToggle.run();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) {
			pressedVisual = false;
		}
		return super.mouseReleased(event);
	}

	@Override
	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int width = getWidth();
		int height = getHeight();
		boolean hovered = isHovered;
		boolean on = isEnabled.getAsBoolean();
		boolean switchOnly = width <= 56;
		if (!switchOnly) {
			UiStyle.drawRowBackground(guiGraphics, x, y, width, height, hovered, pressedVisual, active);
		}

		int segmentWidth = SWITCH_WIDTH;
		int segmentHeight = Math.max(12, Math.min(16, height - 8));
		int segmentX = switchRightEdge != null
			? switchRightEdge - segmentWidth
			: switchOnly ? x + Math.max(0, (width - segmentWidth) / 2) : x + width - SWITCH_RIGHT_PADDING - segmentWidth;
		int segmentY = y + (height - segmentHeight) / 2;
		updateAnimation(on);
		float onVisual = Mth.clamp(onVisualRaw, 0.0f, 1.0f);
		float onEased = on ? UiAnimations.easeOutCubic(onVisual) : easeInCubic(onVisual);
		float pressDepth = UiAnimations.easeOutCubic(Mth.clamp(pressVisualRaw, 0.0f, 1.0f));
		UiStyle.drawToggleSegmentAnimated(guiGraphics, segmentX, segmentY, segmentWidth, segmentHeight, onEased, pressDepth, hovered, active);
		if (!switchOnly) {
			renderLabel(guiGraphics, x, y, height, segmentX);
		}
	}

	private void updateAnimation(boolean on) {
		long now = System.currentTimeMillis();
		if (!animInit || !UiAnimations.enabled()) {
			animInit = true;
			onVisualRaw = on ? 1.0f : 0.0f;
			pressVisualRaw = pressedVisual ? 1.0f : 0.0f;
			lastAnimMs = now;
			return;
		}
		float deltaSeconds = Math.max(0L, now - lastAnimMs) / 1000.0f;
		lastAnimMs = now;
		onVisualRaw += ((on ? 1.0f : 0.0f) - onVisualRaw) * Mth.clamp(deltaSeconds / 0.10f, 0.0f, 1.0f);
		if (pressedVisual) {
			pressVisualRaw = 1.0f;
		} else {
			pressVisualRaw += (0.0f - pressVisualRaw) * Mth.clamp(deltaSeconds / 0.035f, 0.0f, 1.0f);
		}
	}

	private void renderLabel(GuiGraphics guiGraphics, int x, int y, int height, int segmentX) {
		var font = Minecraft.getInstance().font;
		Component text = active ? Component.literal(label) : Component.literal(label).withStyle(ChatFormatting.GRAY);
		int textX = x + LABEL_LEFT_PADDING;
		if (iconRenderer != null) {
			int iconSize = ICON_SIZE;
			iconRenderer.render(guiGraphics, textX, y + Math.max(0, (height - iconSize) / 2) - 1, iconSize, active);
			textX += iconSize + ICON_TEXT_GAP;
		}
		int textY = y + Math.max(0, (height - font.lineHeight) / 2) - 1;
		int maxWidth = Math.max(0, segmentX - textX - LABEL_SWITCH_GAP);
		if (font.width(text) > maxWidth) {
			String ellipsis = "...";
			String value = maxWidth > font.width(ellipsis)
				? font.plainSubstrByWidth(text.getString(), maxWidth - font.width(ellipsis)) + ellipsis
				: "";
			text = Component.literal(value);
		}
		guiGraphics.drawString(font, text, textX, textY, 0xFFFFFFFF, false);
	}

	private static float easeInCubic(float value) {
		float clamped = Mth.clamp(value, 0.0f, 1.0f);
		return clamped * clamped * clamped;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
	}
}
