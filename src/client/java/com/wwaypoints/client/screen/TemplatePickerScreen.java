package com.wwaypoints.client.screen;

import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

public final class TemplatePickerScreen extends com.wwaypoints.client.compat.CompatScreen {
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
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;

	private UiButton applyButton;

	public TemplatePickerScreen(Screen parent, Runnable onApplied) {
		super(Component.literal("Use Template"));
		this.parent = parent;
		this.onApplied = onApplied;
	}

	/** Constructor arguments, read by the OneClient-native window. */
	Screen nativeParent() { return parent; }
	Runnable nativeOnApplied() { return onApplied; }

	@Override
	protected void init() {
		this.clearWidgets();
		Minecraft mc = Minecraft.getInstance();
		screenScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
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

		int gap = 6;
		int bw = 88;
		int groupW = bw * 2 + gap;
		int groupX = panelX + (panelW - groupW) / 2;
		int by = panelY + panelH - pad - btnH;

		applyButton = new UiButton(groupX + bw + gap, by, bw, btnH, Component.literal("Apply"), this::applySelected, true, UiButton.Style.PRIMARY);
		addRenderableWidget(applyButton);

		UiButton cancel = new UiButton(groupX, by, bw, btnH, Component.literal("Cancel"), this::closeScreen);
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
	public boolean mouseScrolled(
		double mouseX,
		double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		//? if <1.20.2
		//double deltaX = 0.0;
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (isMouseOverList(mx, my)) {
			scrollRow = UiListViewport.scrollRowByWheel(scrollRow, deltaY, templates.size(), visibleRows);
			return true;
		}
		//? if >=1.20.2 {
		return super.mouseScrolled(mx, my, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mx, my, deltaY);
		*///?}
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent e = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (e.button() == 0 && handleScrollbarClick(e.x(), e.y())) {
			return true;
		}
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

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent e = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (e.button() == 0 && draggingScrollbar) {
			scrollbarDragTo(e.y());
			return true;
		}
		return super.mouseDragged(e, dragX / screenScale, dragY / screenScale);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent e = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (e.button() == 0 && draggingScrollbar) {
			draggingScrollbar = false;
			return true;
		}
		return super.mouseReleased(e);
	}

	private boolean isMouseOverList(double mouseX, double mouseY) {
		return TemplateListUi.contains(mouseX, mouseY, listX, listY, listW, listH);
	}

	private int indexAt(double mouseX, double mouseY) {
		return TemplateListUi.indexAt(mouseY, listY, rowH, visibleRows, scrollRow, templates.size());
	}

	private boolean handleScrollbarClick(double mouseX, double mouseY) {
		if (templates.size() <= visibleRows) {
			return false;
		}
		int trackX = listX + listW + 3;
		if (!UiListViewport.scrollbarTrackContains(mouseX, mouseY, trackX, listY, listH, 5)) {
			return false;
		}
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(listY, listH, visibleRows, templates.size(), scrollRow, 18);
		if (thumb == null) {
			return false;
		}
		if (mouseY >= thumb.y() && mouseY <= thumb.y() + thumb.height()) {
			scrollbarGrabOffset = mouseY - thumb.y();
		} else {
			scrollbarGrabOffset = thumb.height() / 2.0;
			scrollbarDragTo(mouseY);
		}
		draggingScrollbar = true;
		return true;
	}

	private void scrollbarDragTo(double mouseY) {
		scrollRow = UiListViewport.scrollRowForScrollbarClick(mouseY, scrollbarGrabOffset, listY, listH, visibleRows, templates.size(), 18);
	}

	private void applySelected() {
		if (selectedIdx < 0 || selectedIdx >= templates.size()) {
			return;
		}
		WaypointTemplates.Template t = templates.get(selectedIdx);
		if (t == null) return;
		if (WaypointsClient.applyTemplate(t)) {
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
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(screenScale, screenScale);
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			guiGraphics.fill(0, 0, this.width, this.height, UiTheme.overlayDim());
		}
		int w = panelW > 0 ? panelW : PANEL_W;
		int h = panelH > 0 ? panelH : PANEL_H;
		guiGraphics.fill(panelX - 6, panelY - 6, panelX + w + 6, panelY + h + 6,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupPanelShadow() : 0x30000000);
		guiGraphics.fill(panelX, panelY, panelX + w, panelY + h,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupPanelBg() : UiTheme.panelBg());
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, panelX, panelY, w, h, UiTheme.panelBorder());
		guiGraphics.fill(panelX, panelY, panelX + w, panelY + 24,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupHeaderBg() : UiTheme.panelHeaderBg());
		guiGraphics.drawCenteredString(this.font, this.title, panelX + w / 2, panelY + 8, UiTheme.text());

		// List box
		guiGraphics.fill(listX, listY, listX + listW, listY + listH, UiTheme.controlBgDisabled());
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, listX, listY, listW, listH, UiTheme.panelBorder());

		if (templates.isEmpty()) {
			TemplateListUi.renderEmpty(guiGraphics, this.font, "No templates yet", panelX + w / 2, listY + listH / 2);
			super.render(guiGraphics, mx, my, delta);
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
			return;
		}

		guiGraphics.enableScissor(sc(listX), sc(listY), sc(listX + listW), sc(listY + listH));
		int end = Math.min(templates.size(), scrollRow + visibleRows);
		for (int i = scrollRow; i < end; i++) {
			int y = listY + (i - scrollRow) * rowH;
			boolean hovered = isMouseOverList(mx, my) && my >= y && my <= y + rowH;
			boolean selected = i == selectedIdx;
			int bg = selected ? UiTheme.rowSelectedBg() : hovered ? UiTheme.rowHoverBg() : 0;
			if (bg != 0) {
				guiGraphics.fill(listX + 1, y, listX + listW - 1, y + rowH, bg);
			}

			WaypointTemplates.Template t = templates.get(i);
			if (t == null) continue;
			String iconId = t.group != null ? (t.group.iconId != null ? t.group.iconId : "minecraft:grass_block") : "minecraft:grass_block";
			int iconX = listX + 4;
			int iconY = y + Math.max(2, (rowH - 16) / 2);
			WaypointIcons.renderIcon(guiGraphics, iconId, iconX, iconY);

			int count = t.members != null ? t.members.size() : 0;
			String name = t.name != null ? t.name : "Template";
			int textX = listX + 26;
			int textY = y + Math.max(2, (rowH - 8) / 2);
			guiGraphics.drawString(this.font, Component.literal(name), textX, textY, 0xFFE6E6E6, false);
			String countText = count + " wp";
			int countW = this.font.width(countText);
			guiGraphics.drawString(this.font, Component.literal(countText), listX + listW - 6 - countW, textY, UiTheme.textSubtle(), false);
		}
		guiGraphics.disableScissor();

		TemplateListUi.renderScrollbar(guiGraphics, templates.size(), visibleRows, scrollRow, listX, listY, listW, listH);

		super.render(guiGraphics, mx, my, delta);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	private void closeScreen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}
}
