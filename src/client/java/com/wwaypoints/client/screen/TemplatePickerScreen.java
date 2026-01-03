package com.wwaypoints.client.screen;

import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class TemplatePickerScreen extends Screen {
	private static final int PANEL_W = 420;
	private static final int PANEL_H = 280;
	private static final int PAD = 10;
	private static final int ROW_H = 26;

	private final Screen parent;
	private final Runnable onApplied;

	private List<WaypointTemplates.Template> templates = List.of();
	private int scrollRow;
	private int selectedIdx = -1;

	private int panelX;
	private int panelY;
	private int listX;
	private int listY;
	private int listW;
	private int listH;
	private int visibleRows;
	private int panelW;
	private int panelH;
	private int pad;
	private int rowH;
	private int btnH;
	private float ui;
	private float screenScale = 1.0f;

	private Button applyButton;

	public TemplatePickerScreen(Screen parent, Runnable onApplied) {
		super(Component.literal("Use Template"));
		this.parent = parent;
		this.onApplied = onApplied;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		Minecraft mc = Minecraft.getInstance();
		screenScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));
		ui = 1.0f;
		panelW = Math.min(PANEL_W, Math.max(220, this.width - 24));
		panelH = Math.min(PANEL_H, Math.max(180, this.height - 24));
		pad = PAD;
		rowH = ROW_H;
		btnH = 20;

		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;
		listX = panelX + pad;
		listY = panelY + 34;
		listW = panelW - pad * 2;
		listH = panelH - 34 - 44;
		visibleRows = Math.max(1, listH / rowH);

		templates = new ArrayList<>(WaypointTemplates.all());
		if (selectedIdx >= templates.size()) selectedIdx = -1;

		applyButton = Button.builder(Component.literal("Apply"), b -> applySelected())
			.bounds(panelX + panelW - pad - 150, panelY + panelH - pad - btnH, 70, btnH).build();
		addRenderableWidget(applyButton);

		Button cancel = Button.builder(Component.literal("Cancel"), b -> closeScreen())
			.bounds(panelX + panelW - pad - 70, panelY + panelH - pad - btnH, 70, btnH).build();
		addRenderableWidget(cancel);

		refreshButtons();
	}

	private int sc(int v) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return v;
	}

	private void refreshButtons() {
		boolean ok = selectedIdx >= 0 && selectedIdx < templates.size();
		if (applyButton != null) {
			applyButton.active = ok;
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (isMouseOverList(mx, my)) {
			int maxRow = Math.max(0, templates.size() - visibleRows);
			scrollRow = Mth.clamp(scrollRow - (int) Math.signum(deltaY), 0, maxRow);
			return true;
		}
		return super.mouseScrolled(mx, my, deltaX, deltaY);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent e = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (e.button() == 0 && isMouseOverList(e.x(), e.y())) {
			int idx = indexAt(e.x(), e.y());
			if (idx >= 0 && idx < templates.size()) {
				selectedIdx = idx;
				refreshButtons();
				if (doubleClick) {
					applySelected();
				}
				return true;
			}
		}
		return super.mouseClicked(e, doubleClick);
	}

	private boolean isMouseOverList(double mouseX, double mouseY) {
		return mouseX >= listX && mouseX <= (listX + listW) && mouseY >= listY && mouseY <= (listY + listH);
	}

	private int indexAt(double mouseX, double mouseY) {
		int row = (int) ((mouseY - listY) / rowH);
		if (row < 0 || row >= visibleRows) return -1;
		int idx = scrollRow + row;
		return idx >= 0 && idx < templates.size() ? idx : -1;
	}

	private void applySelected() {
		if (selectedIdx < 0 || selectedIdx >= templates.size()) {
			return;
		}
		WaypointTemplates.Template t = templates.get(selectedIdx);
		if (t == null) return;
		if (wWaypointsClient.applyTemplate(t)) {
			if (parent instanceof WaypointListScreen list) {
				list.showStatusToast("Template applied: " + (t.name != null ? t.name : "Template"));
			}
			if (onApplied != null) {
				onApplied.run();
			}
			closeScreen();
		} else {
			if (parent instanceof WaypointListScreen list) {
				list.showStatusToast("Cannot apply template: waypoints in the way");
			}
		}
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);
		guiGraphics.fill(0, 0, this.width, this.height, 0xA0000000);
		int w = panelW > 0 ? panelW : PANEL_W;
		int h = panelH > 0 ? panelH : PANEL_H;
		guiGraphics.fill(panelX - 4, panelY - 4, panelX + w + 4, panelY + h + 4, 0x50000000);
		guiGraphics.fill(panelX, panelY, panelX + w, panelY + h, 0xC0101010);
		guiGraphics.fill(panelX, panelY, panelX + w, panelY + 24, 0x80202020);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + w / 2, panelY + 8, 0xFFFFFFFF);

		// List box
		guiGraphics.fill(listX, listY, listX + listW, listY + listH, 0x20101010);
		guiGraphics.renderOutline(listX, listY, listW, listH, 0x30303030);

		if (templates.isEmpty()) {
			guiGraphics.drawCenteredString(this.font, Component.literal("No templates yet"), panelX + PANEL_W / 2, listY + listH / 2 - 4, 0xFF8FA0B3);
			super.render(guiGraphics, mx, my, delta);
			guiGraphics.pose().popMatrix();
			return;
		}

		guiGraphics.enableScissor(sc(listX), sc(listY), sc(listX + listW), sc(listY + listH));
		int end = Math.min(templates.size(), scrollRow + visibleRows);
		for (int i = scrollRow; i < end; i++) {
			int y = listY + (i - scrollRow) * rowH;
			boolean hovered = isMouseOverList(mx, my) && my >= y && my <= y + rowH;
			boolean selected = i == selectedIdx;
			int bg = selected ? 0x50335468 : hovered ? 0x2A2A2A2A : 0;
			if (bg != 0) {
				guiGraphics.fill(listX + 1, y, listX + listW - 1, y + rowH, bg);
			}

			WaypointTemplates.Template t = templates.get(i);
			if (t == null) continue;
			String iconId = t.group != null ? (t.group.iconId != null ? t.group.iconId : "minecraft:grass_block") : "minecraft:grass_block";
			ItemStack stack = WaypointIcons.stack(iconId);
			int iconX = listX + 4;
			int iconY = y + Math.max(2, (rowH - 16) / 2);
			guiGraphics.renderItem(stack, iconX, iconY);

			int count = t.members != null ? t.members.size() : 0;
			String name = t.name != null ? t.name : "Template";
			int textX = listX + 26;
			int textY = y + Math.max(2, (rowH - 8) / 2);
			guiGraphics.drawString(this.font, Component.literal(name), textX, textY, 0xFFE6E6E6, false);
			String countText = count + " wp";
			int countW = this.font.width(countText);
			guiGraphics.drawString(this.font, Component.literal(countText), listX + listW - 6 - countW, textY, 0xFF8FA0B3, false);
		}
		guiGraphics.disableScissor();

		// Scrollbar
		if (templates.size() > visibleRows) {
			int trackX = listX + listW + 3;
			int trackY0 = listY;
			int trackY1 = listY + listH;
			int trackH = trackY1 - trackY0;
			int thumbH = Math.max(18, (int) Math.round((double) visibleRows / (double) templates.size() * trackH));
			int maxRow = Math.max(1, templates.size() - visibleRows);
			int thumbY = trackY0 + (int) Math.round((scrollRow / (double) maxRow) * (trackH - thumbH));
			guiGraphics.fill(trackX, trackY0, trackX + 2, trackY1, 0x3FFFFFFF);
			guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xB0FFFFFF);
		}

		super.render(guiGraphics, mx, my, delta);
		guiGraphics.pose().popMatrix();
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	private void closeScreen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			mc.setScreen(parent);
		}
	}
}
