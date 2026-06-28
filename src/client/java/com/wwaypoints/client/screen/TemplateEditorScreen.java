package com.wwaypoints.client.screen;

import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class TemplateEditorScreen extends Screen {
	private static final int PANEL_W = 520;
	private static final int PANEL_H = 320;
	private static final int PAD = 10;
	private static final int ROW_H = 26;

	private final Screen parent;
	private final Runnable onApplied;

	private List<WaypointTemplates.Template> templates = List.of();
	private int scrollRow;
	private int selectedIdx = -1;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int listX;
	private int listY;
	private int listW;
	private int listH;
	private int visibleRows;
	private int pad;
	private int rowH;
	private int btnH;
	private float ui;
	private float screenScale = 1.0f;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;

	private UiButton renameButton;
	private UiButton deleteButton;
	private UiButton editGroupButton;
	private UiButton applyButton;

	private String statusToastText;
	private long statusToastUntilMs;

	private boolean contextMenuOpen;
	private int contextMenuX;
	private final List<ContextAction> contextMenuActions = new ArrayList<>();
	private int contextPad = 4;
	private int contextRowHeight = 18;
	private int contextHpad = 8;

	public TemplateEditorScreen(Screen parent) {
		this(parent, null);
	}

	public TemplateEditorScreen(Screen parent, Runnable onApplied) {
		super(Component.literal("Templates"));
		this.parent = parent;
		this.onApplied = onApplied;
	}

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
		pad = PAD;
		rowH = ROW_H;
		btnH = 20;

		panelW = Math.min(PANEL_W, Math.max(220, this.width - 24));
		panelH = Math.min(PANEL_H, Math.max(180, this.height - 24));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;
		listX = panelX + pad;
		listY = panelY + UiScale.s(34, ui, 28);
		listW = panelW - pad * 2;
		listH = panelH - UiScale.s(34, ui, 28) - UiScale.s(44, ui, 34);
		visibleRows = Math.max(1, listH / rowH);

		templates = new ArrayList<>(WaypointTemplates.all());
		if (selectedIdx >= templates.size()) selectedIdx = -1;

		int bottomY = panelY + panelH - pad - btnH;
		int right = panelX + panelW - pad;
		int bw = UiScale.s(90, ui, 70);
		int gap = UiScale.s(6, ui, 3);

		applyButton = new UiButton(panelX + pad, bottomY, bw, btnH, Component.literal("Apply"), this::applySelected, false, UiButton.Style.PRIMARY);
		addRenderableWidget(applyButton);

		renameButton = new UiButton(panelX + pad + (bw + gap), bottomY, bw, btnH, Component.literal("Rename"), this::renameSelected);
		addRenderableWidget(renameButton);

		editGroupButton = new UiButton(panelX + pad + (bw + gap) * 2, bottomY, bw, btnH, Component.literal("Edit Group"), this::editGroupSelected);
		addRenderableWidget(editGroupButton);

		deleteButton = new UiButton(panelX + pad + (bw + gap) * 3, bottomY, bw, btnH, Component.literal("Delete"), this::deleteSelected, false, UiButton.Style.DANGER);
		addRenderableWidget(deleteButton);

		UiButton back = new UiButton(right - bw, bottomY, bw, btnH, Component.literal("Back"), this::closeScreen);
		addRenderableWidget(back);

		refreshButtons();
		closeContextMenu();
	}

	private int sc(int v) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return v;
	}

	private void reload() {
		templates = new ArrayList<>(WaypointTemplates.all());
		if (selectedIdx >= templates.size()) selectedIdx = -1;
		scrollRow = UiListViewport.clampScrollRow(scrollRow, templates.size(), visibleRows);
		refreshButtons();
	}

	private void refreshButtons() {
		boolean ok = selectedIdx >= 0 && selectedIdx < templates.size();
		if (applyButton != null) applyButton.active = ok;
		if (renameButton != null) renameButton.active = ok;
		if (deleteButton != null) deleteButton.active = ok;
		if (editGroupButton != null) editGroupButton.active = ok;
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (super.keyPressed(event)) {
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && contextMenuOpen) {
			closeContextMenu();
			return true;
		}
		if (event != null && event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE) {
			deleteSelected();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (contextMenuOpen) {
			closeContextMenu();
		}
		if (isMouseOverList(mx, my)) {
			scrollRow = UiListViewport.scrollRowByWheel(scrollRow, deltaY, templates.size(), visibleRows);
			return true;
		}
		return super.mouseScrolled(mx, my, deltaX, deltaY);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent e = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());

		if (contextMenuOpen && e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			if (handleContextMenuClick(e.x(), e.y())) {
				return true;
			}
			if (!isMouseOverContextMenu(e.x(), e.y())) {
				closeContextMenu();
			}
		}

		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && handleScrollbarClick(e.x(), e.y())) {
			return true;
		}

		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && isMouseOverList(e.x(), e.y())) {
			int idx = indexAt(e.x(), e.y());
			if (idx >= 0 && idx < templates.size()) {
				selectedIdx = idx;
				refreshButtons();
				openContextMenu((int) e.x());
				return true;
			}
			return true;
		}

		if (e.button() == 0 && isMouseOverList(e.x(), e.y())) {
			closeContextMenu();
			int idx = indexAt(e.x(), e.y());
			if (idx >= 0 && idx < templates.size()) {
				selectedIdx = idx;
				refreshButtons();
				if (doubleClick) {
					editGroupSelected();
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
		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingScrollbar) {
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
		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingScrollbar) {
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

	private WaypointTemplates.Template selected() {
		return (selectedIdx >= 0 && selectedIdx < templates.size()) ? templates.get(selectedIdx) : null;
	}

	private void showStatusToast(String text) {
		if (text == null || text.isBlank()) return;
		statusToastText = text;
		statusToastUntilMs = System.currentTimeMillis() + 2400L;
	}

	private void applySelected() {
		WaypointTemplates.Template t = selected();
		if (t == null) return;
		if (WaypointsClient.applyTemplate(t)) {
			String name = t.name != null ? t.name : "Template";
			showStatusToast("Template applied: " + name);
			if (parent instanceof WaypointListScreen list) {
				list.showStatusToast("Template applied: " + name);
			}
			if (onApplied != null) {
				onApplied.run();
			}
			closeScreen();
		} else {
			showStatusToast("Cannot apply template: waypoints in the way");
		}
	}

	private void renameSelected() {
		WaypointTemplates.Template t = selected();
		if (t == null || t.name == null) return;
		if (this.minecraft != null) {
			this.minecraft.setScreen(new TemplateRenameScreen(this, t.name, newName -> {
				if (newName != null && !newName.isBlank()) {
					WaypointTemplates.renameTemplate(t.name, newName);
					reload();
				}
			}));
		}
	}

	private void editGroupSelected() {
		WaypointTemplates.Template t = selected();
		if (t == null || t.name == null) return;
		if (this.minecraft != null) {
			this.minecraft.setScreen(new TemplateGroupSettingsScreen(this, t.name, () -> {
				reload();
				if (this.minecraft != null) {
					this.minecraft.setScreen(this);
				}
			}));
		}
	}

	private void deleteSelected() {
		WaypointTemplates.Template t = selected();
		if (t == null || t.name == null || this.minecraft == null) return;
		Screen prev = this;
		this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
			Minecraft mc = Minecraft.getInstance();
			if (confirmed) {
				WaypointTemplates.deleteTemplate(t.name);
			}
			if (mc != null) {
				mc.setScreen(prev);
				if (prev instanceof TemplateEditorScreen editor) {
					editor.reload();
				}
			}
		}, Component.literal("Delete template?"), Component.literal("This cannot be undone.")));
	}

	private void openContextMenu(int x) {
		contextMenuActions.clear();
		if (selected() == null) {
			contextMenuOpen = false;
			return;
		}
		contextMenuActions.add(new ContextAction("Apply", false, this::applySelected));
		contextMenuActions.add(new ContextAction("Rename", false, this::renameSelected));
		contextMenuActions.add(new ContextAction("Edit Group", false, this::editGroupSelected));
		contextMenuActions.add(new ContextAction("Delete", true, this::deleteSelected));

		contextMenuX = x;
		contextMenuOpen = true;
	}

	private void closeContextMenu() {
		contextMenuOpen = false;
		contextMenuActions.clear();
	}

	private int contextMenuWidth() {
		int width = 0;
		for (ContextAction action : contextMenuActions) {
			if (action != null) {
				width = Math.max(width, this.font.width(action.label));
			}
		}
		return Math.max(140, width + contextHpad * 2);
	}

	private int contextMenuHeight() {
		return contextPad * 2 + contextMenuActions.size() * contextRowHeight;
	}

	private int contextMenuLeft() {
		int width = contextMenuWidth();
		int minX = listX;
		int maxX = listX + listW - width;
		return UiRenderUtil.clampInt(contextMenuX, minX, Math.max(minX, maxX));
	}

	private int contextMenuTop() {
		int height = contextMenuHeight();
		int bottom = listY + listH;
		int top = bottom - height;
		int minY = listY;
		int maxY = bottom - height;
		return UiRenderUtil.clampInt(top, minY, Math.max(minY, maxY));
	}

	private boolean isMouseOverContextMenu(double mouseX, double mouseY) {
		if (!contextMenuOpen || contextMenuActions.isEmpty()) {
			return false;
		}
		int menuX = contextMenuLeft();
		int menuY = contextMenuTop();
		int w = contextMenuWidth();
		int h = contextMenuHeight();
		return mouseX >= menuX && mouseX <= menuX + w && mouseY >= menuY && mouseY <= menuY + h;
	}

	private boolean handleContextMenuClick(double mouseX, double mouseY) {
		if (!contextMenuOpen || contextMenuActions.isEmpty()) {
			return false;
		}
		if (!isMouseOverContextMenu(mouseX, mouseY)) {
			return false;
		}
		int idx = (int) ((mouseY - contextMenuTop() - contextPad) / contextRowHeight);
		if (idx < 0 || idx >= contextMenuActions.size()) {
			return true;
		}
		ContextAction action = contextMenuActions.get(idx);
		if (action != null && action.action != null) {
			action.action.run();
		}
		closeContextMenu();
		return true;
	}

	private void renderContextMenu(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (!contextMenuOpen || contextMenuActions.isEmpty()) {
			return;
		}
		int menuX = contextMenuLeft();
		int menuY = contextMenuTop();
		int w = contextMenuWidth();
		int h = contextMenuHeight();
		guiGraphics.fill(menuX, menuY, menuX + w, menuY + h, 0xE0101010);
		guiGraphics.fill(menuX, menuY, menuX + w, menuY + 1, UiTheme.ACCENT);
		guiGraphics.fill(menuX, menuY + h - 1, menuX + w, menuY + h, UiTheme.ACCENT);

		int rowY = menuY + contextPad;
		for (int i = 0; i < contextMenuActions.size(); i++) {
			ContextAction action = contextMenuActions.get(i);
			boolean hovered = mouseX >= menuX && mouseX <= menuX + w && mouseY >= rowY && mouseY <= rowY + contextRowHeight;
			if (hovered) {
				guiGraphics.fill(menuX + 1, rowY, menuX + w - 1, rowY + contextRowHeight, 0x2A4C9AFF);
			}
			int color = action != null && action.destructive ? 0xFFDD6B6B : 0xFFE6E6E6;
			String label = action != null ? action.label : "";
			guiGraphics.drawString(this.font, Component.literal(label), menuX + contextHpad, rowY + 5, color, false);
			rowY += contextRowHeight;
		}
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		ScaledPanelFrame.Mouse mouse = ScaledPanelFrame.render(
			guiGraphics, this.font, this.title, mouseX, mouseY, this.width, this.height, screenScale, panelX, panelY, panelW, panelH
		);
		int mx = mouse.x();
		int my = mouse.y();

		if (statusToastText != null && !statusToastText.isBlank() && System.currentTimeMillis() <= statusToastUntilMs) {
			int w = this.font.width(statusToastText) + 10;
			int x = panelX + (panelW - w) / 2;
			int y = panelY + 26;
			guiGraphics.fill(x, y, x + w, y + 14, UiTheme.PANEL_HEADER_BG);
			guiGraphics.drawString(this.font, Component.literal(statusToastText), x + 5, y + 3, UiTheme.TEXT_MUTED, false);
		}

		guiGraphics.fill(listX, listY, listX + listW, listY + listH, UiTheme.CONTROL_BG_DISABLED);
		guiGraphics.renderOutline(listX, listY, listW, listH, UiTheme.PANEL_BORDER);

		if (templates.isEmpty()) {
			guiGraphics.drawCenteredString(this.font, Component.literal("No templates yet"), panelX + panelW / 2, listY + listH / 2 - 4, UiTheme.TEXT_SUBTLE);
			super.render(guiGraphics, mx, my, delta);
			guiGraphics.pose().popMatrix();
			return;
		}

		guiGraphics.enableScissor(sc(listX), sc(listY), sc(listX + listW), sc(listY + listH));
		int end = Math.min(templates.size(), scrollRow + visibleRows);
		for (int i = scrollRow; i < end; i++) {
			int y = listY + (i - scrollRow) * rowH;
			boolean hovered = isMouseOverList(mouseX, mouseY) && mouseY >= y && mouseY <= y + rowH;
			boolean selected = i == selectedIdx;
			int bg = selected ? UiTheme.ROW_SELECTED_BG : hovered ? UiTheme.ROW_HOVER_BG : 0;
			if (bg != 0) {
				guiGraphics.fill(listX + 1, y, listX + listW - 1, y + rowH, bg);
			}
			if (selected) {
				guiGraphics.fill(listX + 1, y, listX + 3, y + rowH, UiTheme.ROW_SELECTED_STRIP);
			}

			WaypointTemplates.Template t = templates.get(i);
			if (t == null) continue;
			String iconId = t.group != null ? (t.group.iconId != null ? t.group.iconId : "minecraft:grass_block") : "minecraft:grass_block";
			int iconX = listX + UiScale.s(4, ui, 2);
			int iconY = y + Math.max(2, (rowH - 16) / 2);
			WaypointIcons.renderIcon(guiGraphics, iconId, iconX, iconY);

			int count = t.members != null ? t.members.size() : 0;
			String name = t.name != null ? t.name : "Template";
			int textX = listX + UiScale.s(26, ui, 18);
			int textY = y + Math.max(2, (rowH - 8) / 2);
			guiGraphics.drawString(this.font, Component.literal(name), textX, textY, UiTheme.TEXT, false);
			String countText = count + " wp";
			int countW = this.font.width(countText);
			guiGraphics.drawString(this.font, Component.literal(countText), listX + listW - UiScale.s(6, ui, 4) - countW, textY, UiTheme.TEXT_SUBTLE, false);
		}
		guiGraphics.disableScissor();

		TemplateListUi.renderScrollbar(guiGraphics, templates.size(), visibleRows, scrollRow, listX, listY, listW, listH);

		super.render(guiGraphics, mx, my, delta);
		renderContextMenu(guiGraphics, mx, my);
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

	private record ContextAction(String label, boolean destructive, Runnable action) {
	}
}
