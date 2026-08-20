package com.wwaypoints.client.screen;

import com.wwaypoints.client.FolderNavigationKeybindService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

final class FolderKeybindRowWidget extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private static final int LABEL_LEFT_PADDING = 10;
	private static final int ICON_SIZE = 16;
	private static final int ICON_TEXT_GAP = 7;
	private static final int VALUE_RIGHT_PADDING = 12;
	private static final int VALUE_MIN_WIDTH = 78;
	private static final ResourceLocation KEYBOARD_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/nav_controls.png");

	private final Supplier<String> keybindSupplier;
	private final BooleanSupplier captureActive;
	private final Runnable onBeginCapture;
	private boolean pressedVisual;

	FolderKeybindRowWidget(int x, int y, int width, int height, Supplier<String> keybindSupplier, BooleanSupplier captureActive, Runnable onBeginCapture) {
		super(x, y, width, height, Component.empty());
		this.keybindSupplier = keybindSupplier;
		this.captureActive = captureActive != null ? captureActive : () -> false;
		this.onBeginCapture = onBeginCapture;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			pressedVisual = true;
			if (onBeginCapture != null) {
				onBeginCapture.run();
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
		UiStyle.drawRowBackground(guiGraphics, x, y, width, height, hovered, pressedVisual, active);

		int iconX = x + LABEL_LEFT_PADDING;
		int iconY = y + Math.max(0, (height - ICON_SIZE) / 2) - 1;
		WaypointListRenderUtil.blitTintedScaledIcon(guiGraphics, KEYBOARD_ICON, iconX, iconY, ICON_SIZE, ICON_SIZE, 16, active ? 0xFF9AA0A8 : 0xFF6C727A);

		var font = Minecraft.getInstance().font;
		Component label = active ? Component.literal("Keybind") : Component.literal("Keybind").withStyle(ChatFormatting.GRAY);
		int textX = iconX + ICON_SIZE + ICON_TEXT_GAP;
		int textY = y + Math.max(0, (height - font.lineHeight) / 2) - 1;
		int valueW = valueWidth(font);
		int valueX = x + width - VALUE_RIGHT_PADDING - valueW;
		int maxLabelW = Math.max(0, valueX - textX - 8);
		if (font.width(label) > maxLabelW) {
			label = Component.literal(maxLabelW > font.width("...") ? font.plainSubstrByWidth(label.getString(), maxLabelW - font.width("...")) + "..." : "");
		}
		guiGraphics.drawString(font, label, textX, textY, active ? 0xFFFFFFFF : 0xFF888888, false);

		Component value = displayLabel();
		String valueText = value.getString();
		int valueMaxW = Math.max(0, valueW - 12);
		if (font.width(valueText) > valueMaxW && valueMaxW > font.width("...")) {
			valueText = font.plainSubstrByWidth(valueText, valueMaxW - font.width("...")) + "...";
		}
		int valueH = Math.max(14, Math.min(18, height - 6));
		int valueY = y + (height - valueH) / 2;
		int bg = captureActive.getAsBoolean() ? 0x403A5A86 : (hovered && active ? 0x22FFFFFF : 0x18000000);
		guiGraphics.fill(valueX, valueY, valueX + valueW, valueY + valueH, active ? bg : 0x18101010);
		guiGraphics.fill(valueX, valueY, valueX + 1, valueY + valueH, captureActive.getAsBoolean() ? 0x8069B0FF : 0x24FFFFFF);
		int valueColor = !active ? 0xFF888888 : (captureActive.getAsBoolean() ? 0xFFBFDFFF : 0xFFE8EEF4);
		guiGraphics.drawCenteredString(font, Component.literal(valueText), valueX + valueW / 2, valueY + Math.max(0, (valueH - font.lineHeight) / 2), valueColor);
	}

	private int valueWidth(net.minecraft.client.gui.Font font) {
		int textW = font.width(displayLabel());
		return Math.max(VALUE_MIN_WIDTH, Math.min(Math.max(0, getWidth() / 2), textW + 18));
	}

	private Component displayLabel() {
		if (captureActive.getAsBoolean()) {
			return Component.literal("> Press key <");
		}
		return FolderNavigationKeybindService.displayLabel(keybindSupplier != null ? keybindSupplier.get() : null);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
	}
}
