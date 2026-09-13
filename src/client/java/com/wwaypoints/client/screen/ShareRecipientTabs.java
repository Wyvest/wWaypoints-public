package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Settings tab-strip presentation with press/drag preview and release-to-select input. */
final class ShareRecipientTabs extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final List<SettingsTabStripRow> tabs = new ArrayList<>();
	private final Supplier<ShareRecipientFilter> selected;
	private final Consumer<ShareRecipientFilter> select;
	private final PillIndicator indicator;
	private int pressed = -1;
	private long lastFrame;

	ShareRecipientTabs(int x, int y, int width, int height, Supplier<ShareRecipientFilter> selected,
		PillIndicator indicator, Consumer<ShareRecipientFilter> select) {
		super(x, y, width, height, Component.literal("Player filters"));
		this.selected = selected;
		this.select = select;
		this.indicator = indicator;
		ShareRecipientFilter[] filters = ShareRecipientFilter.values();
		for (int i = 0; i < filters.length; i++) {
			int left = x + width * i / filters.length;
			int right = x + width * (i + 1) / filters.length;
			tabs.add(new SettingsTabStripRow(filters[i].label(), null, i, left, y, right - left, height));
		}
	}

	@Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime() / 1_000_000;
		indicator.tick(lastFrame == 0 ? 0 : now - lastFrame);
		lastFrame = now;
		SettingsNavigationRenderer.renderTabStrip(graphics, Minecraft.getInstance().font,
			active ? mouseX : -1, active ? mouseY : -1, tabs, true, indicator,
			pressed >= 0 ? SettingsPillGroup.PRIMARY_TAB : SettingsPillGroup.NONE, pressed,
			row -> row.subTab == selected.get().ordinal());
	}

	@Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event == null || event.button() != 0 || !active || !visible) return false;
		pressed = SettingsNavigationModel.tabStripIndexAt(tabs, event.x(), event.y());
		return pressed >= 0;
	}

	@Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (event == null || event.button() != 0 || pressed < 0) return false;
		int hit = SettingsNavigationModel.tabStripIndexAt(tabs, event.x(), event.y());
		if (hit >= 0) pressed = hit;
		return true;
	}

	@Override public boolean mouseReleased(MouseButtonEvent event) {
		if (event == null || event.button() != 0 || pressed < 0) return false;
		pressed = -1;
		int hit = SettingsNavigationModel.tabStripIndexAt(tabs, event.x(), event.y());
		if (active && hit >= 0) select.accept(ShareRecipientFilter.values()[hit]);
		return true;
	}

	@Override protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, Component.literal("Player filters, " + selected.get().label() + " selected"));
	}
}
