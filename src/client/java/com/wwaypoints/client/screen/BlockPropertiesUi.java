package com.wwaypoints.client.screen;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.components.AbstractWidget;

final class BlockPropertiesUi {
	static final int WIDTH = 460;
	static final int PRESET_HEIGHT = 334;
	static final int WAYPOINT_HEIGHT = 286;
	static final int ROW_HEIGHT = 40;
	static final int ROW_GAP = 8;
	static final int CONTENT_TOP = 40;
	static final int PADDING = 14;
	static final int MODAL_BG = UiTheme.POPUP_PANEL_BG;
	static final int MODAL_HEADER_BG = UiTheme.POPUP_HEADER_BG;

	private BlockPropertiesUi() {}

	static BlockPropertiesToggle toggle(int x, int y, String label,
		BooleanSupplier getter, Runnable action) {
		BlockPropertiesToggle toggle = new BlockPropertiesToggle(x, y, label, getter, action);
		toggle.setMessage(Component.literal(label));
		return toggle;
	}

	/** Keep the mandatory Block Only state explicit in both preset editors and narration. */
	private static int labelY(int y, int lineHeight) {
		return y + (ROW_HEIGHT - (15 + lineHeight - 2)) / 2;
	}

	static void addPresetBlockDisplayRow(Consumer<AbstractWidget> add, BlockPropertiesToggle control,
		int x, int y, int w, boolean blockOnly) {
		String description = blockOnly ? "Always on for the Block Only preset." : "Show the block highlight.";
		control.setLocked(blockOnly);
		control.setMessage(Component.literal("Block Display. " + description));
		addRow(add, control, x, y, w, "Block Display", description);
	}

	/** Shared row geometry for waypoint and preset dialogs. */
	static void addRow(Consumer<AbstractWidget> add, AbstractWidget control,
		int x, int y, int w, String label, String description) {
		boolean toggle = control instanceof BlockPropertiesToggle;
		int controlW = toggle ? 14 : Math.min(154, Math.max(112, w / 2 - 16));
		control.setX(toggle ? x : x + w - controlW - 10);
		control.setY(toggle ? y : y + (ROW_HEIGHT - 24) / 2);
		control.setWidth(toggle ? w : controlW);
		CompatWidget.setHeight(control, toggle ? ROW_HEIGHT : 24);
		add.accept(new RenderCallbackWidget(x, y, w, ROW_HEIGHT, (g, mx, my, delta) -> {
			var font = Minecraft.getInstance().font;
			UiRenderUtil.fillRounded(g, x, y, x + w, y + ROW_HEIGHT, toggle && control.active && (control.isMouseOver(mx, my) || control.isFocused())
				? UiTheme.CONTROL_BG_STRONG_HOVER : UiTheme.CONTROL_BG_STRONG);
			UiRenderUtil.outlineRounded(g, x, y, x + w, y + ROW_HEIGHT, UiTheme.PANEL_BORDER);
			int labelW = labelWidth(control, x, w);
			int labelY = labelY(y, font.lineHeight);
			g.drawString(font, Component.literal(font.plainSubstrByWidth(label, labelW)).withStyle(ChatFormatting.BOLD), x + 8, labelY,
				control.active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);
			g.drawString(font, font.plainSubstrByWidth(description, labelW), x + 8, labelY + 15, UiTheme.TEXT_SUBTLE, false);
		}));
		if (SettingsRowReverts.supports(control)) {
			var font = Minecraft.getInstance().font;
			Component text = Component.literal(font.plainSubstrByWidth(label, labelWidth(control, x, w))).withStyle(ChatFormatting.BOLD);
			SettingsRevertButton reset = SettingsRowReverts.besideLabel(control, (DefaultSetting) control,
				label, x + 8, labelY(y, font.lineHeight), font.width(text));
			if (control instanceof BlockPropertiesToggle rowToggle) rowToggle.setResetButton(reset);
			add.accept(reset);
		}
		add.accept(control);
	}

	private static int labelWidth(AbstractWidget control, int x, int w) {
		int available = control instanceof BlockPropertiesToggle ? w - 50 : control.getX() - x - 18;
		if (control instanceof BlockPropertiesToggle toggle && toggle.isLocked()) available -= 22;
		return Math.max(1, available - (SettingsRowReverts.supports(control) ? SettingsRowReverts.LABEL_SPACE : 0));
	}

	static UiTextureButton closeButton(int x, int y, int width, Runnable close) {
		return new UiTextureButton(x + width - 24, y + 3, 18, 18, Component.literal("Close Block Properties"),
			SettingsTopControlsFactory::closeIcon, 16, 0, close).withStrongChrome();
	}

	static void renderChrome(GuiGraphics g, int x, int y, int w, int h) {
		g.hLine(x + 1, x + w - 2, y + 24, UiTheme.PANEL_BORDER);
		g.hLine(x + PADDING, x + w - PADDING - 1, y + h - 44, UiTheme.PANEL_BORDER);
	}

	static Component thicknessLabel(float value, boolean overridden) {
		return Component.literal(String.format(java.util.Locale.ROOT, overridden ? "%.1f" : "Default (%.1f)", value));
	}

	static void setActive(
		AbstractWidget blockDisplay,
		boolean blockDisplayActive,
		boolean dependentActive,
		AbstractWidget... dependentWidgets
	) {
		if (blockDisplay != null) {
			blockDisplay.active = blockDisplayActive;
		}
		if (dependentWidgets == null) {
			return;
		}
		for (AbstractWidget widget : dependentWidgets) {
			if (widget != null) {
				widget.active = dependentActive;
			}
		}
	}
}
