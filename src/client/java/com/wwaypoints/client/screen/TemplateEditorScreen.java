package com.wwaypoints.client.screen;

import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TemplateEditorScreen extends Screen {
	private static final int PANEL_W = PresetLibraryScreen.BASE_PANEL_W;
	private static final int PANEL_H = PresetLibraryScreen.BASE_PANEL_H;
	private static final int PAD = 12;
	private static final int HEADER_H = 24;
	private static final int ROW_H = PresetLibraryScreen.MY_PRESET_ROW_H;
	private static final int ROW_ACTION_SIZE = 28;
	private static final int ROW_ACTION_GAP = 10;
	private static final int USE_ACTION_W = 88;
	private static final int NAME_FIELD_H = 20;
	private static final Identifier USE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/click.png");

	private final Screen parent;
	private final Runnable onApplied;

	private List<WaypointTemplates.Template> templates = List.of();
	private final Map<String, List<AbstractWidget>> templateRowWidgets = new HashMap<>();
	private final Map<String, Double> templateAnimatedRows = new HashMap<>();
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
	private boolean templateDragActive;
	private boolean templateDragMoved;
	private int templateDragStartIdx = -1;
	private int templateDragTargetIdx = -1;
	private double templateDragStartY;
	private double templateDragCurrentY;
	private String draggingTemplateName;
	private EditBox renameBox;
	private String editingTemplateName;

	private String statusToastText;
	private int statusToastColor = UiTheme.TEXT_MUTED;
	private long statusToastUntilMs;
	private String lastTemplateNameClick;
	private long lastTemplateNameClickMs;
	private boolean importModalOpen;
	private long importModalOpenedAtMs;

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
		renameBox = null;
		Minecraft mc = Minecraft.getInstance();
		ModConfig cfg = WaypointsClient.getConfig();
		float baseScale = UiScale.menuScaleFactor(mc, cfg);
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		final float targetW = 760.0F;
		final float targetH = 560.0F;
		float fitScale = Math.min(1.0F, Math.min(actualW / targetW, actualH / targetH));
		screenScale = Mth.clamp(Math.min(baseScale, fitScale), 0.25F, baseScale);
		double actualGuiScale = mc.getWindow().getGuiScale();
		if (actualGuiScale > 0.0) {
			int effectivePx = Math.max(1, (int)Math.floor(screenScale * actualGuiScale));
			float snappedScale = (float)(effectivePx / actualGuiScale);
			if (snappedScale <= screenScale) {
				screenScale = snappedScale;
			}
		}
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		ui = 1.0f;
		pad = PAD;
		rowH = ROW_H;
		btnH = PresetLibraryScreen.MY_PRESET_FOOTER_BUTTON_H;

		panelW = Math.min(PANEL_W, Math.max(560, this.width - 56));
		panelH = Math.min(PANEL_H, Math.max(320, this.height - 56));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;
		listX = panelX + pad;
		listY = rowsTop();
		listW = panelW - pad * 2;
		listH = rowsBottom() - rowsTop();
		visibleRows = Math.max(1, listH / rowH);

		templates = new ArrayList<>(WaypointTemplates.all());
		if (selectedIdx >= templates.size()) selectedIdx = -1;
		templateRowWidgets.clear();

		int bottomY = panelY + panelH - pad - btnH;
		int right = panelX + panelW - pad;
		int importW = 88;
		int doneW = 80;
		PresetActionButton importButton = new PresetActionButton(right - doneW - 7 - importW, bottomY, importW, btnH, Component.literal("Import"), PresetLibraryScreen.IMPORT_ICON, this::importTemplate, false);
		addRenderableWidget(importButton);

		UiButton back = new UiButton(right - doneW, bottomY, doneW, btnH, Component.literal("Done"), this::closeScreen);
		addRenderableWidget(back);

		initTemplateRowWidgets();
	}

	private int sc(int v) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return v;
	}

	void reload() {
		templates = new ArrayList<>(WaypointTemplates.all());
		if (selectedIdx >= templates.size()) selectedIdx = -1;
		scrollRow = UiListViewport.clampScrollRow(scrollRow, templates.size(), visibleRows);
		this.init();
	}

	void selectTemplateByName(String name) {
		if (name == null || name.isBlank()) {
			return;
		}
		for (int i = 0; i < templates.size(); i++) {
			WaypointTemplates.Template template = templates.get(i);
			if (template != null && template.name != null && template.name.equalsIgnoreCase(name)) {
				selectedIdx = i;
				if (selectedIdx < scrollRow) {
					scrollRow = selectedIdx;
				} else if (selectedIdx >= scrollRow + visibleRows) {
					scrollRow = selectedIdx - visibleRows + 1;
				}
				scrollRow = UiListViewport.clampScrollRow(scrollRow, templates.size(), visibleRows);
				refreshButtons();
				return;
			}
		}
	}

	Minecraft minecraftClient() {
		return this.minecraft;
	}

	void setStatus(String text, int color) {
		if (text == null || text.isBlank()) return;
		statusToastText = text;
		statusToastColor = color;
		statusToastUntilMs = System.currentTimeMillis() + 2400L;
	}

	private void refreshButtons() {
	}

	private MyPresetRowLayout templateRowLayout() {
		int rowX = listX + 8;
		int rowW = Math.max(1, listW - 16);
		int deleteW = ROW_ACTION_SIZE;
		int shareW = ROW_ACTION_SIZE;
		int editW = ROW_ACTION_SIZE;
		int useW = USE_ACTION_W;
		int actionRight = rowX + rowW - 14;
		int deleteX = actionRight - deleteW;
		int editX = deleteX - ROW_ACTION_GAP - editW;
		int shareX = editX - ROW_ACTION_GAP - shareW;
		int useX = shareX - ROW_ACTION_GAP - useW;
		int previewSize = 60;
		int previewX = rowX + 44;
		int dragX = rowX + 18;
		int nameX = previewX + previewSize + 16;
		int nameRight = useX - 18;
		return new MyPresetRowLayout(
			rowX, rowW, dragX, previewX, previewSize, nameX, nameRight,
			useX, useW,
			useX, 0, useX, 0, editX, editW, shareX, shareW, deleteX, deleteW
		);
	}

	private int templateRowTop(int index) {
		return rowsTop() + index * ROW_H - scrollRow * ROW_H;
	}

	private int visualTemplateIndex(int index, WaypointTemplates.Template template) {
		if (!templateDragMoved || draggingTemplateName == null || templateDragStartIdx < 0 || templateDragTargetIdx < 0) {
			return index;
		}
		if (template != null && template.name != null && draggingTemplateName.equals(template.name)) {
			return templateDragTargetIdx;
		}
		if (templateDragTargetIdx > templateDragStartIdx && index > templateDragStartIdx && index <= templateDragTargetIdx) {
			return index - 1;
		}
		if (templateDragTargetIdx < templateDragStartIdx && index >= templateDragTargetIdx && index < templateDragStartIdx) {
			return index + 1;
		}
		return index;
	}

	private double animatedTemplateRowY(WaypointTemplates.Template template, int targetY) {
		String key = templateKey(-1, template);
		if (key == null || key.isBlank()) {
			return targetY;
		}
		if (!UiAnimations.enabled()) {
			templateAnimatedRows.put(key, (double)targetY);
			return targetY;
		}
		double current = templateAnimatedRows.getOrDefault(key, (double)targetY);
		double next = current + ((double)targetY - current) * 0.14;
		if (Math.abs(next - targetY) < 0.35) {
			next = targetY;
		}
		templateAnimatedRows.put(key, next);
		return next;
	}

	private void pruneTemplateAnimations() {
		java.util.HashSet<String> keys = new java.util.HashSet<>();
		for (int i = 0; i < templates.size(); i++) {
			keys.add(templateKey(i, templates.get(i)));
		}
		templateAnimatedRows.keySet().removeIf(key -> !keys.contains(key));
	}

	private void initTemplateRowWidgets() {
		MyPresetRowLayout layout = templateRowLayout();
		for (int i = 0; i < templates.size(); i++) {
			WaypointTemplates.Template template = templates.get(i);
			String key = templateKey(i, template);
			int rowY = templateRowTop(i);
			WaypointTemplates.Template captured = template;
			PresetActionButton use = new PresetActionButton(
				layout.keybindX(), rowY + (ROW_H - ROW_ACTION_SIZE) / 2, layout.keybindW(), ROW_ACTION_SIZE,
				Component.literal("Use"),
				USE_ICON,
				() -> {
					selectTemplate(captured);
					applySelected();
				},
				false,
				false,
				true
			);
			registerTemplateRowWidget(key, use);
			addRenderableWidget(use);

			PresetActionButton share = new PresetActionButton(
				layout.shareX(), rowY + (ROW_H - ROW_ACTION_SIZE) / 2, layout.shareW(), ROW_ACTION_SIZE,
				Component.literal("Export"),
				PresetLibraryScreen.SHARE_ICON,
				() -> {
					selectTemplate(captured);
					exportSelected();
				},
				false,
				true
			);
			registerTemplateRowWidget(key, share);
			addRenderableWidget(share);

			PresetActionButton edit = new PresetActionButton(
				layout.editX(), rowY + (ROW_H - ROW_ACTION_SIZE) / 2, layout.editW(), ROW_ACTION_SIZE,
				Component.literal("Edit"),
				PresetLibraryScreen.EDIT_ICON,
				() -> {
					selectTemplate(captured);
					editGroupSelected();
				},
				false,
				true
			);
			registerTemplateRowWidget(key, edit);
			addRenderableWidget(edit);

			PresetActionButton delete = new PresetActionButton(
				layout.deleteX(), rowY + (ROW_H - ROW_ACTION_SIZE) / 2, layout.deleteW(), ROW_ACTION_SIZE,
				Component.literal("Delete"),
				PresetLibraryScreen.DELETE_ICON,
				() -> {
					selectTemplate(captured);
					deleteSelected();
				},
				true,
				true
			);
			registerTemplateRowWidget(key, delete);
			addRenderableWidget(delete);
			initInlineRenameBox(captured, layout, rowY, Math.max(80, layout.nameRight() - layout.nameX()));
		}
		updateTemplateRowWidgetPositions();
	}

	private void initInlineRenameBox(WaypointTemplates.Template template, MyPresetRowLayout layout, int rowY, int renameW) {
		if (template == null || template.name == null || !template.name.equals(editingTemplateName)) {
			return;
		}
		String renameValue = template.name;
		int inlineRenameW = Math.min(renameW, Math.max(Math.min(118, renameW), this.font.width(renameValue) + 34));
		renameBox = new EditBox(this.font, layout.nameX() - 4, rowY + (ROW_H - NAME_FIELD_H) / 2, inlineRenameW, NAME_FIELD_H, Component.literal("Template name"));
		renameBox.setMaxLength(64);
		renameBox.setBordered(true);
		renameBox.setValue(renameValue);
		renameBox.setCursorPosition(renameBox.getValue().length());
		renameBox.setHighlightPos(renameBox.getCursorPosition());
		addRenderableWidget(renameBox);
		this.setFocused(renameBox);
		renameBox.setFocused(true);
	}

	private void registerTemplateRowWidget(String key, AbstractWidget widget) {
		if (key == null || widget == null) return;
		templateRowWidgets.computeIfAbsent(key, ignored -> new ArrayList<>()).add(widget);
	}

	private String templateKey(int index, WaypointTemplates.Template template) {
		if (template != null && template.name != null && !template.name.isBlank()) {
			return template.name;
		}
		return "#" + index;
	}

	private void selectTemplate(WaypointTemplates.Template template) {
		if (template == null) return;
		for (int i = 0; i < templates.size(); i++) {
			if (templates.get(i) == template || (template.name != null && templates.get(i) != null && template.name.equals(templates.get(i).name))) {
				selectedIdx = i;
				return;
			}
		}
	}

	private void updateTemplateRowWidgetPositions() {
		if (templateRowWidgets.isEmpty()) return;
		int rowsTop = rowsTop();
		int rowsBottom = rowsBottom();
		MyPresetRowLayout layout = templateRowLayout();
		for (int i = 0; i < templates.size(); i++) {
			WaypointTemplates.Template template = templates.get(i);
			String key = templateKey(i, template);
			List<AbstractWidget> widgets = templateRowWidgets.get(key);
			if (widgets == null || widgets.isEmpty()) continue;
			int visualIndex = visualTemplateIndex(i, template);
			int targetY = templateRowTop(visualIndex);
			int rowY = (int)Math.round(animatedTemplateRowY(template, targetY));
			boolean dragging = template != null && template.name != null && template.name.equals(draggingTemplateName) && templateDragMoved;
			boolean intersects = !dragging && rowY + ROW_H - 4 > rowsTop && rowY < rowsBottom;
			for (AbstractWidget widget : widgets) {
				if (widget == null) continue;
				widget.visible = intersects;
				if (!intersects) continue;
				widget.setY(rowY + (ROW_H - widget.getHeight()) / 2);
				if (widget instanceof PresetActionButton actionButton) {
					actionButton.setVerticalClip(rowsTop, rowsBottom);
				}
			}
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && importModalOpen) {
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				closeImportModal();
			}
			return true;
		}
		if (event != null && editingTemplateName != null) {
			if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
				commitInlineRename();
				return true;
			}
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				cancelInlineRename();
				return true;
			}
		}
		if (super.keyPressed(event)) {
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
		if (importModalOpen) {
			return true;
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
		if (importModalOpen) {
			return handleImportModalClick(e.x(), e.y(), e.button());
		}
		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && renameBox != null && editingTemplateName != null) {
			if (renameBox.isMouseOver(e.x(), e.y())) {
				return super.mouseClicked(e, doubleClick);
			}
			commitInlineRename();
		}

		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && handleScrollbarClick(e.x(), e.y())) {
			return true;
		}

		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && super.mouseClicked(e, doubleClick)) {
			return true;
		}

		if (e.button() == 0 && isMouseOverList(e.x(), e.y())) {
			int idx = indexAt(e.x(), e.y());
			if (idx >= 0 && idx < templates.size()) {
				selectedIdx = idx;
				if (isMouseOverDragHandle(e.x(), e.y(), idx)) {
					templateDragActive = true;
					templateDragMoved = false;
					templateDragStartIdx = idx;
					templateDragTargetIdx = idx;
					templateDragStartY = e.y();
					templateDragCurrentY = e.y();
					WaypointTemplates.Template template = templates.get(idx);
					draggingTemplateName = template != null ? template.name : null;
					return true;
				}
				if (isMouseOverTemplateName(e.x(), e.y(), idx)) {
					WaypointTemplates.Template template = templates.get(idx);
					long now = System.currentTimeMillis();
					boolean timedDoubleClick = template != null
						&& template.name != null
						&& template.name.equals(lastTemplateNameClick)
						&& now - lastTemplateNameClickMs <= 450L;
					lastTemplateNameClick = template != null ? template.name : null;
					lastTemplateNameClickMs = now;
					if (doubleClick || timedDoubleClick) {
						beginInlineRename(template);
						return true;
					}
					templateDragActive = true;
					templateDragMoved = false;
					templateDragStartIdx = idx;
					templateDragTargetIdx = idx;
					templateDragStartY = e.y();
					templateDragCurrentY = e.y();
					draggingTemplateName = template != null ? template.name : null;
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
		if (importModalOpen) {
			return true;
		}
		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingScrollbar) {
			scrollbarDragTo(e.y());
			return true;
		}
		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && templateDragActive) {
			handleTemplateDrag(e.y());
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
		if (importModalOpen) {
			return true;
		}
		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingScrollbar) {
			draggingScrollbar = false;
			return true;
		}
		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && templateDragActive) {
			if (templateDragMoved && draggingTemplateName != null && templateDragTargetIdx >= 0) {
				WaypointTemplates.moveTemplateToIndex(draggingTemplateName, templateDragTargetIdx);
				selectedIdx = Mth.clamp(templateDragTargetIdx, 0, Math.max(0, templates.size() - 1));
			}
			clearTemplateDrag();
			this.init();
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

	private boolean isMouseOverDragHandle(double mouseX, double mouseY, int idx) {
		if (idx < 0 || idx >= templates.size()) {
			return false;
		}
		MyPresetRowLayout layout = templateRowLayout();
		int rowY = templateRowTop(idx);
		int handleRight = layout.previewX() + layout.previewSize() + 8;
		return mouseX >= layout.rowX() && mouseX <= handleRight && mouseY >= rowY && mouseY <= rowY + ROW_H - 4;
	}

	private boolean isMouseOverTemplateName(double mouseX, double mouseY, int idx) {
		if (idx < 0 || idx >= templates.size()) {
			return false;
		}
		MyPresetRowLayout layout = templateRowLayout();
		int rowY = templateRowTop(idx);
		return mouseX >= layout.nameX() - 8 && mouseX <= layout.nameRight() + 8 && mouseY >= rowY && mouseY <= rowY + ROW_H - 4;
	}

	private void handleTemplateDrag(double mouseY) {
		if (!templateDragActive || templateDragStartIdx < 0 || templates.isEmpty()) {
			return;
		}
		templateDragCurrentY = mouseY;
		if (!templateDragMoved && Math.abs(mouseY - templateDragStartY) > 6.0) {
			templateDragMoved = true;
		}
		if (!templateDragMoved) {
			return;
		}
		maybeAutoScrollForDrag(mouseY);
		int idx = indexForDrag(mouseY);
		if (idx >= 0) {
			templateDragTargetIdx = idx;
		}
	}

	private int indexForDrag(double mouseY) {
		if (templates.isEmpty() || rowH <= 0) {
			return -1;
		}
		int row = (int)((mouseY - listY) / rowH);
		row = Mth.clamp(row, 0, Math.max(0, visibleRows - 1));
		return Mth.clamp(scrollRow + row, 0, templates.size() - 1);
	}

	private void maybeAutoScrollForDrag(double mouseY) {
		int maxRow = UiListViewport.maxScrollRow(templates.size(), visibleRows);
		int edge = 38;
		if (mouseY <= listY + edge && scrollRow > 0) {
			scrollRow = Math.max(0, scrollRow - 1);
		} else if (mouseY >= listY + listH - edge && scrollRow < maxRow) {
			scrollRow = Math.min(maxRow, scrollRow + 1);
		}
	}

	private void clearTemplateDrag() {
		templateDragActive = false;
		templateDragMoved = false;
		templateDragStartIdx = -1;
		templateDragTargetIdx = -1;
		templateDragStartY = 0.0;
		templateDragCurrentY = 0.0;
		draggingTemplateName = null;
	}

	private boolean handleImportModalClick(double mouseX, double mouseY, int button) {
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return true;
		}
		int modalW = importModalW();
		int modalH = importModalH();
		int x = importModalX();
		int y = importModalY();
		ImportDropModalUi.Action action = ImportDropModalUi.click(x, y, modalW, modalH, mouseX, mouseY, button);
		switch (action) {
			case BROWSE -> TemplateLibraryImportExport.browseImportTemplate(this);
			case CLOSE -> closeImportModal();
			default -> {
			}
		}
		return true;
	}

	private int importModalW() {
		return Math.min(390, panelW - 88);
	}

	private int importModalH() {
		return Math.min(286, panelH - 96);
	}

	private int importModalX() {
		return panelX + (panelW - importModalW()) / 2;
	}

	private int importModalY() {
		return panelY + (panelH - importModalH()) / 2;
	}

	private boolean handleScrollbarClick(double mouseX, double mouseY) {
		if (templates.size() <= visibleRows) {
			return false;
		}
		int trackX = templateScrollbarTrackX();
		if (mouseX < trackX - 5 || mouseX > trackX + 9 || mouseY < rowsTop() || mouseY > rowsBottom()) {
			return false;
		}
		UiListViewport.ScrollbarThumb thumb = templateScrollbarThumb();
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
		scrollRow = UiListViewport.scrollRowForScrollbarClick(mouseY, scrollbarGrabOffset, rowsTop(), templateScrollbarTrackH(), visibleRows, templates.size(), 24);
	}

	private WaypointTemplates.Template selected() {
		return (selectedIdx >= 0 && selectedIdx < templates.size()) ? templates.get(selectedIdx) : null;
	}

	private void showStatusToast(String text) {
		if (text == null || text.isBlank()) return;
		statusToastText = text;
		statusToastColor = UiTheme.TEXT_MUTED;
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
		beginInlineRename(t);
	}

	private void beginInlineRename(WaypointTemplates.Template template) {
		if (template == null || template.name == null || template.name.isBlank()) {
			return;
		}
		clearTemplateDrag();
		editingTemplateName = template.name;
		this.init();
	}

	private void commitInlineRename() {
		if (editingTemplateName == null || renameBox == null) {
			editingTemplateName = null;
			renameBox = null;
			return;
		}
		String oldName = editingTemplateName;
		String value = renameBox.getValue() != null ? renameBox.getValue().trim() : "";
		editingTemplateName = null;
		renameBox = null;
		if (!value.isEmpty()) {
			WaypointTemplates.renameTemplate(oldName, value);
			templates = new ArrayList<>(WaypointTemplates.all());
			selectTemplateByName(value);
		}
		this.init();
	}

	private void cancelInlineRename() {
		editingTemplateName = null;
		renameBox = null;
		this.init();
	}

	private void editGroupSelected() {
		WaypointTemplates.Template t = selected();
		if (t == null || t.name == null) return;
		if (this.minecraft != null) {
			ScreenPopupHost.open(this, new TemplateGroupSettingsScreen(this, t.name, () -> {
				reload();
				if (this.minecraft != null) {
					ScreenPopupHost.closeTo(this);
				}
			}));
		}
	}

	private void exportSelected() {
		WaypointTemplates.Template t = selected();
		if (t == null) return;
		TemplateLibraryImportExport.shareTemplate(this, t);
	}

	private void importTemplate() {
		openImportModal();
	}

	private void openImportModal() {
		importModalOpen = true;
		importModalOpenedAtMs = System.currentTimeMillis();
	}

	void closeImportModal() {
		importModalOpen = false;
		importModalOpenedAtMs = 0L;
	}

	private void deleteSelected() {
		WaypointTemplates.Template t = selected();
		if (t == null || t.name == null || this.minecraft == null) return;
		ScreenPopupHost.open(this, new StyledConfirmPopupScreen(this,
			Component.literal("Delete template?"),
			Component.literal("This cannot be undone."),
			confirmed -> {
			if (confirmed) {
				WaypointTemplates.deleteTemplate(t.name);
			}
			reload();
		}));
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		int mx = (int)Math.round(mouseX / screenScale);
		int my = (int)Math.round(mouseY / screenScale);
		renderFrame(guiGraphics, mouseX, mouseY);

		if (statusToastText != null && !statusToastText.isBlank() && System.currentTimeMillis() <= statusToastUntilMs) {
			int w = this.font.width(statusToastText) + 10;
			int x = panelX + (panelW - w) / 2;
			int y = panelY + 26;
			guiGraphics.fill(x, y, x + w, y + 14, UiTheme.PANEL_HEADER_BG);
			guiGraphics.drawString(this.font, Component.literal(statusToastText), x + 5, y + 3, statusToastColor, false);
		}

		renderSubtitle(guiGraphics);

		if (templates.isEmpty()) {
			TemplateListUi.renderEmpty(guiGraphics, this.font, "No templates yet. Create one from a waypoint group.", panelX + panelW / 2, listY + listH / 2);
		} else {
			MyPresetRowLayout layout = templateRowLayout();
			int rowX = layout.rowX();
			int rowW = layout.rowW();
			int nameMaxW = Math.max(0, layout.nameRight() - layout.nameX());
			pruneTemplateAnimations();
			guiGraphics.enableScissor(sc(rowX), sc(rowsTop()), sc(rowX + rowW + 8), sc(rowsBottom()));
			for (int i = 0; i < templates.size(); i++) {
				WaypointTemplates.Template t = templates.get(i);
				int visualIndex = visualTemplateIndex(i, t);
				int y = (int)Math.round(animatedTemplateRowY(t, templateRowTop(visualIndex)));
				if (y + ROW_H < rowsTop() || y > rowsBottom()) continue;
				boolean dragging = t != null && t.name != null && t.name.equals(draggingTemplateName) && templateDragMoved;
				if (dragging) continue;
				boolean hovered = mx >= rowX && mx <= rowX + rowW && my >= y && my <= y + rowH;
				int bg = hovered ? 0x4A202831 : 0x3813171B;
				guiGraphics.fill(rowX, y, rowX + rowW, y + rowH - 4, bg);
				guiGraphics.renderOutline(rowX, y, rowW, rowH - 4, hovered ? UiTheme.CONTROL_BORDER_HOVER : 0x604F5964);

				if (t == null) continue;
				renderDragDots(guiGraphics, layout.dragX(), y + 26, 0xFF7F8994);
				int previewSize = layout.previewSize();
				int previewX = layout.previewX();
				int previewY = y + (rowH - 4 - previewSize) / 2;
				TemplatePreviewRenderer.renderPreviewBox(guiGraphics, t, previewX, previewY, previewSize);

				String name = t.name != null ? t.name : "Template";
				if (nameMaxW > 0 && (editingTemplateName == null || !name.equals(editingTemplateName))) {
					guiGraphics.drawString(this.font, Component.literal(ellipsize(name, nameMaxW)), layout.nameX(), y + (ROW_H - this.font.lineHeight) / 2 - 1, UiTheme.TEXT, false);
				}
			}
			renderTemplateDragPreview(guiGraphics, my, nameMaxW);
			guiGraphics.disableScissor();
			renderTemplateScrollbar(guiGraphics);
		}

		renderFooterHint(guiGraphics);

		updateTemplateRowWidgetPositions();
		super.render(guiGraphics, mx, my, delta);
		renderImportModal(guiGraphics, mx, my);
		guiGraphics.pose().popMatrix();
	}

	private int rowsTop() {
		return panelY + HEADER_H + 42;
	}

	private int rowsBottom() {
		return panelY + panelH - PAD - btnH - 30;
	}

	private int footerTextY() {
		return panelY + panelH - PAD - btnH - 15;
	}

	private void renderFrame(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.pose().pushMatrix();
		graphics.pose().scale(screenScale, screenScale);
		graphics.fill(0, 0, this.width, this.height, UiTheme.OVERLAY_DIM);
		graphics.fill(panelX - 8, panelY - 8, panelX + panelW + 8, panelY + panelH + 8, 0xE80B0D10);
		graphics.renderOutline(panelX - 8, panelY - 8, panelW + 16, panelH + 16, 0x80606A75);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0x70101010);
		graphics.renderOutline(panelX, panelY, panelW, panelH, UiTheme.PANEL_BORDER);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, UiTheme.PANEL_HEADER_BG);
		graphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 5, UiTheme.TEXT);
	}

	private String ellipsize(String text, int width) {
		String s = text != null ? text : "";
		if (width <= 0) {
			return "";
		}
		String ellipsis = "...";
		if (this.font.width(s) > width && width > this.font.width(ellipsis)) {
			return this.font.plainSubstrByWidth(s, width - this.font.width(ellipsis)) + ellipsis;
		}
		return this.font.plainSubstrByWidth(s, width);
	}

	private void renderSubtitle(GuiGraphics graphics) {
		int contentX = panelX + PAD + 8;
		int subtitleY = panelY + HEADER_H + 18;
		graphics.drawString(this.font, Component.literal("Manage, reorder, and share your templates."), contentX, subtitleY, UiTheme.TEXT_MUTED, false);
	}

	private void renderFooterHint(GuiGraphics graphics) {
		if (statusToastText != null && !statusToastText.isBlank() && System.currentTimeMillis() <= statusToastUntilMs) {
			return;
		}
		int contentX = panelX + PAD + 8;
		String hint = "Drag and drop to reorder templates.";
		int doneW = 80;
		int importW = 88;
		int gap = 7;
		int actionLeft = panelX + panelW - PAD - doneW - gap - importW;
		int maxHintW = Math.max(40, actionLeft - contentX - 14);
		if (this.font.width(hint) > maxHintW && maxHintW > this.font.width("...")) {
			hint = this.font.plainSubstrByWidth(hint, maxHintW - this.font.width("...")) + "...";
		}
		graphics.drawString(this.font, Component.literal(hint), contentX, footerTextY(), UiTheme.TEXT_MUTED, false);
	}

	private void renderTemplateScrollbar(GuiGraphics graphics) {
		if (templates.size() <= visibleRows) {
			return;
		}
		int trackX = templateScrollbarTrackX();
		int trackY = rowsTop();
		int trackH = templateScrollbarTrackH();
		UiListViewport.ScrollbarThumb thumb = templateScrollbarThumb();
		if (thumb == null) {
			return;
		}
		graphics.fill(trackX, trackY, trackX + 4, trackY + trackH, 0x301D232A);
		graphics.fill(trackX, thumb.y(), trackX + 4, thumb.y() + thumb.height(), draggingScrollbar ? 0xFFE5EDF7 : 0xAA7A8490);
	}

	private void renderTemplateDragPreview(GuiGraphics graphics, int mouseY, int nameW) {
		if (draggingTemplateName == null || !templateDragMoved || templateDragTargetIdx < 0) {
			return;
		}
		MyPresetRowLayout layout = templateRowLayout();
		int rowX = layout.rowX();
		int rowW = layout.rowW();
		int targetY = templateRowTop(Math.max(0, templateDragTargetIdx));
		graphics.fill(rowX + 4, targetY - 2, rowX + rowW - 4, targetY + 1, UiTheme.ACCENT);
		WaypointTemplates.Template dragging = null;
		for (WaypointTemplates.Template template : templates) {
			if (template != null && draggingTemplateName.equals(template.name)) {
				dragging = template;
				break;
			}
		}
		if (dragging == null) {
			return;
		}
		int y = (int)Math.round(templateDragCurrentY - ROW_H / 2.0);
		y = Math.max(templateRowTop(0), Math.min(panelY + panelH - PAD - btnH - 30 - ROW_H, y));
		graphics.fill(rowX, y, rowX + rowW, y + ROW_H - 4, UiTheme.ROW_SELECTED_BG);
		graphics.renderOutline(rowX, y, rowW, ROW_H - 4, UiTheme.ACCENT);
		String label = dragging.name != null ? dragging.name : "Template";
		if (this.font.width(label) > nameW && nameW > this.font.width("...")) {
			label = this.font.plainSubstrByWidth(label, nameW - this.font.width("...")) + "...";
		}
		if (nameW > 0) {
			graphics.drawString(this.font, Component.literal(label), layout.nameX(), y + (ROW_H - this.font.lineHeight) / 2 - 1, UiTheme.TEXT, false);
		}
	}

	private int templateScrollbarTrackX() {
		return panelX + panelW - PAD - 6;
	}

	private int templateScrollbarTrackH() {
		return Math.max(24, rowsBottom() - rowsTop());
	}

	private UiListViewport.ScrollbarThumb templateScrollbarThumb() {
		return UiListViewport.scrollbarThumb(rowsTop(), templateScrollbarTrackH(), visibleRows, templates.size(), scrollRow, 24);
	}

	private void renderDragDots(GuiGraphics graphics, int x, int y, int color) {
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 2; col++) {
				int px = x + col * 8;
				int py = y + row * 8;
				graphics.fill(px, py, px + 4, py + 4, color);
			}
		}
	}

	private void renderImportModal(GuiGraphics graphics, int mouseX, int mouseY) {
		if (!importModalOpen) {
			return;
		}
		int modalW = importModalW();
		int modalH = importModalH();
		int x = importModalX();
		int y = importModalY();
		ImportDropModalUi.render(
			graphics,
			this.font,
			panelX,
			panelY,
			panelW,
			panelH,
			x,
			y,
			modalW,
			modalH,
			importModalOpenedAtMs,
			mouseX,
			mouseY,
			"Import Template",
			"Drag and drop your .wtemplate file here"
		);
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		TemplateLibraryImportExport.onFilesDrop(this, paths);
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
