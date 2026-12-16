package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.UiScale;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class PresetColorPaletteWidget extends com.wwaypoints.client.compat.CompatAbstractWidget {
	static final int PRESET_COLOR_COUNT = 9;
	private static final int SLOT_COUNT = PRESET_COLOR_COUNT + 1;
	private static final int GAP = 3;
	private static final int CUSTOM_COLOR_ICON_TEXTURE_SIZE = 16;

	private final IntFunction<Integer> presetColor;
	private final IntSupplier selectedColor;
	private final IntConsumer onPresetColor;
	private final Runnable onCustomColor;

	PresetColorPaletteWidget(
		int x,
		int y,
		int width,
		int height,
		IntFunction<Integer> presetColor,
		IntSupplier selectedColor,
		IntConsumer onPresetColor,
		Runnable onCustomColor
	) {
		super(x, y, width, height, Component.literal("Fixed color palette"));
		this.presetColor = presetColor;
		this.selectedColor = selectedColor;
		this.onPresetColor = onPresetColor;
		this.onCustomColor = onCustomColor;
	}

	@Override
	public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		PaletteLayout layout = layout(getX(), getY(), getWidth(), getHeight());
		int size = layout.size();
		int startX = layout.startX();
		int y = layout.startY();
		int selected = selectedColor.getAsInt() & 0xFFFFFF;
		boolean presetSelected = false;
		for (int i = 0; i < PRESET_COLOR_COUNT; i++) {
			int rgb = presetColor.apply(i) & 0xFFFFFF;
			boolean selectedSlot = WaypointListColorPickerRenderer.swatchMatches(selected, rgb);
			presetSelected |= selectedSlot;
			renderSlot(g, startX + i * (size + layout.gap()), y, size, rgb, selectedSlot, mouseX, mouseY);
		}

		int customX = startX + PRESET_COLOR_COUNT * (size + layout.gap());
		renderSlot(g, customX, y, size, selected, !presetSelected, mouseX, mouseY);
		int iconSize = customIconSize(size, effectiveGuiPixelScale());
		int tint = readableTint(selected);
		WaypointListRenderUtil.blitTintedScaledIcon(
			g,
			WaypointListScreen.EYEDROPPER_ICON_TEX,
			customX + (size - iconSize) / 2,
			y + (size - iconSize) / 2,
			iconSize,
			iconSize,
			CUSTOM_COLOR_ICON_TEXTURE_SIZE,
			tint
		);
	}

	private void renderSlot(
		GuiGraphics g,
		int x,
		int y,
		int size,
		int rgb,
		boolean selected,
		int mouseX,
		int mouseY
	) {
		g.fill(x, y, x + size, y + size, 0xFF000000 | rgb);
		if (selected) {
			WaypointListColorPickerRenderer.renderSwatchOutline(g, x, y, size, rgb, true, false);
			return;
		}
		boolean hovered = mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
		int border = hovered ? 0xAAFFFFFF : 0x66FFFFFF;
		UiRenderUtil.renderCleanOutline(g, x, y, size, size, border);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event == null || event.button() != 0 || !active || !visible) {
			return false;
		}
		int slot = slotAt(event.x(), event.y());
		if (slot < 0) {
			return false;
		}
		if (slot < PRESET_COLOR_COUNT) {
			onPresetColor.accept(presetColor.apply(slot) & 0xFFFFFF);
		} else {
			onCustomColor.run();
		}
		return true;
	}

	private int slotAt(double mouseX, double mouseY) {
		PaletteLayout layout = layout(getX(), getY(), getWidth(), getHeight());
		int size = layout.size();
		int startX = layout.startX();
		int y = layout.startY();
		if (mouseY < y || mouseY >= y + size) {
			return -1;
		}
		for (int i = 0; i < SLOT_COUNT; i++) {
			int x = startX + i * (size + layout.gap());
			if (mouseX >= x && mouseX < x + size) {
				return i;
			}
		}
		return -1;
	}

	static PaletteLayout layout(int x, int y, int width, int height) {
		int safeWidth = Math.max(SLOT_COUNT, width);
		int gap = safeWidth >= 107 ? GAP : (safeWidth >= 90 ? 2 : (safeWidth >= 49 ? 1 : 0));
		int size = Math.max(1, Math.min(Math.max(1, height), (safeWidth - gap * (SLOT_COUNT - 1)) / SLOT_COUNT));
		int stripWidth = SLOT_COUNT * size + (SLOT_COUNT - 1) * gap;
		int startX = x + Math.max(0, (width - stripWidth) / 2);
		int startY = y + Math.max(0, (height - size) / 2);
		return new PaletteLayout(startX, startY, size, gap, stripWidth);
	}

	static int customIconSize(int slotSize, float effectivePixelScale) {
		int maxLogicalSize = Math.max(3, slotSize - 4);
		float safeScale = Math.max(0.25f, effectivePixelScale);
		int availablePhysicalPixels = Math.max(1, (int)Math.floor(maxLogicalSize * safeScale));
		int nativeMultiples = Math.max(1, availablePhysicalPixels / CUSTOM_COLOR_ICON_TEXTURE_SIZE);
		int crispLogicalSize = Math.max(1, Math.round(nativeMultiples * CUSTOM_COLOR_ICON_TEXTURE_SIZE / safeScale));
		return Math.max(3, Math.min(maxLogicalSize, crispLogicalSize));
	}

	private static float effectiveGuiPixelScale() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getWindow() == null) {
			return 1.0f;
		}
		double minecraftGuiScale = mc.getWindow().getGuiScale();
		if (!(minecraftGuiScale > 0.0)) {
			return 1.0f;
		}
		return UiScale.menuScaleFactor(mc, WaypointsClient.getConfig()) * (float)minecraftGuiScale;
	}

	private static int readableTint(int rgb) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		return r * 299 + g * 587 + b * 114 >= 150000 ? 0xFF111111 : 0xFFFFFFFF;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		out.add(NarratedElementType.TITLE, getMessage());
	}

	record PaletteLayout(int startX, int startY, int size, int gap, int stripWidth) {
	}

	/** Native front ends: palette colors and the current selection, as the classic strip shows them. */
	int nativePresetColor(int slot) { return presetColor.apply(slot) & 0xFFFFFF; }
	int nativeSelectedColor() { return selectedColor.getAsInt() & 0xFFFFFF; }
}
