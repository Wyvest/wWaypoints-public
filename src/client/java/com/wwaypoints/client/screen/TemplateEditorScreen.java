package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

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
import java.util.function.Consumer;

public final class TemplateEditorScreen extends com.wwaypoints.client.compat.CompatScreen {
	private static final int PANEL_W = PresetLibraryScreen.BASE_PANEL_W;
	private static final int PANEL_H = PresetLibraryScreen.BASE_PANEL_H;
	private static final int PAD = 12;
	private static final int HEADER_H = 24;
	private static final int ROW_H = PresetLibraryScreen.MY_PRESET_ROW_H;
	private static final int ROW_ACTION_SIZE = 28;
	private static final int ROW_ACTION_GAP = 10;
	private static final int USE_ACTION_W = 88;
	private static final int NAME_FIELD_H = 20;
	private static final int TITLE_Y = (ROW_H - 4) / 2 - 12;
	private static final int SUMMARY_Y = (ROW_H - 4) / 2 + 4;
	private static final Identifier USE_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/click.png");

	private final Screen parent;
	private final Runnable onApplied;
	private final Consumer<WaypointTemplates.Template> placement;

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
	private Component importFeedback;

	private String initialSelection;

	public TemplateEditorScreen(Screen parent) {
		this(parent, null);
	}

	public TemplateEditorScreen(Screen parent, Runnable onApplied) {
		this(parent, onApplied, null);
	}

	public static void openForPlacement(Screen parent, Consumer<WaypointTemplates.Template> placement) {
		ScreenPopupHost.open(parent, new TemplateEditorScreen(parent, null, java.util.Objects.requireNonNull(placement)));
	}

	private TemplateEditorScreen(Screen parent, Runnable onApplied, Consumer<WaypointTemplates.Template> placement) {
		super(Component.literal("Templates"));
		this.parent = parent;
		this.onApplied = onApplied;
		this.placement = placement;
	}

	/** Opens with [name] selected, as when a template row's Edit is clicked. */
	TemplateEditorScreen selecting(String name) {
		initialSelection = name;
		return this;
	}

	/** Constructor arguments, read by the OneClient-native window. */
	Consumer<WaypointTemplates.Template> nativePlacement() { return placement; }
	Screen nativeParent() { return parent; }
	Runnable nativeOnApplied() { return onApplied; }
	String nativeInitialSelection() { return initialSelection; }

	@Override
	protected void init() {
		String renameDraft = renameBox != null ? renameBox.getValue() : null;
		setFocused(null);
		this.clearWidgets();
        UiDropdown.closeAnyMenu();
		renameBox = null;
		Minecraft mc = Minecraft.getInstance();
		ModConfig cfg = WaypointsClient.getConfig();
		float baseScale = UiScale.menuScaleFactor(mc, cfg);
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		screenScale = ModalScaleFit.fit(baseScale, mc.getWindow().getGuiScale(), actualW, actualH, 616, 344);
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
		scrollRow = UiListViewport.clampScrollRow(scrollRow, templates.size(), visibleRows);
		templateRowWidgets.clear();

		int bottomY = panelY + panelH - pad - btnH;
		int right = panelX + panelW - pad;
		int importW = 88;
		int doneW = 80;
		PresetActionButton importButton = new PresetActionButton(right - doneW - 7 - importW, bottomY, importW, btnH, Component.literal("Import"), PresetLibraryScreen.IMPORT_ICON, this::importTemplate, false);
		addRenderableWidget(importButton);

		UiButton back = new UiButton(right - doneW, bottomY, doneW, btnH, Component.literal("Done"), this::closeScreen);
		addRenderableWidget(back);
		addRenderableWidget(UiDialogClose.button(panelX + panelW, panelY, HEADER_H, this::closeScreen));

		initTemplateRowWidgets(renameDraft);
		if (initialSelection != null) {
			String name = initialSelection;
			initialSelection = null;
			selectTemplateByName(name);
		}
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

	void setImportStatus(String text, int color) {
		if (importModalOpen) importFeedback = Component.literal(text).withStyle(style -> style.withColor(color & 0xFFFFFF));
		else setStatus(text, color);
	}

	private void refreshButtons() {
	}

    private MyPresetRowLayout templateRowLayout() {
        return MyPresetRowLayout.forTemplatePicker(listX + 8, Math.max(1, listW - 16), ROW_ACTION_SIZE, ROW_ACTION_GAP, USE_ACTION_W);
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

	private void initTemplateRowWidgets(String renameDraft) {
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
				TemplateLibraryImportExport.EXPORT_ICON,
				() -> {
					selectTemplate(captured);
					exportSelected();
				},
				false,
				true
			);
			registerTemplateRowWidget(key, share);
			addRenderableWidget(share);

            var preset = TemplateGroupPresetPicker.create(captured, layout.editX(), rowY + (ROW_H - 4 - ROW_ACTION_SIZE) / 2,
                layout.editW(), ROW_ACTION_SIZE, true);
            registerTemplateRowWidget(key, preset);
            addRenderableWidget(preset);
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
			initInlineRenameBox(captured, layout, rowY, Math.max(1, layout.nameRight() - layout.nameX()), renameDraft);
		}
		updateTemplateRowWidgetPositions();
	}

	private void initInlineRenameBox(WaypointTemplates.Template template, MyPresetRowLayout layout, int rowY, int renameW, String renameDraft) {
		if (template == null || template.name == null || !template.name.equals(editingTemplateName)) {
			return;
		}
		String renameValue = renameDraft != null ? renameDraft : template.name;
		int inlineRenameW = Math.min(renameW, Math.max(Math.min(118, renameW), this.font.width(renameValue) + 34));
		renameBox = new EditBox(this.font, layout.nameX() - 4,
			TemplateCardText.renameFieldTop(rowY + TITLE_Y, NAME_FIELD_H),
			inlineRenameW, NAME_FIELD_H, Component.literal("Template name"));
		renameBox.setMaxLength(64);
		renameBox.setBordered(true);
		renameBox.setValue(renameValue);
		renameBox.setCursorPosition(renameBox.getValue().length());
		renameBox.setHighlightPos(renameBox.getCursorPosition());
		registerTemplateRowWidget(template.name, renameBox);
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
		for (int i = 0; i < templates.size(); i++) {
			WaypointTemplates.Template template = templates.get(i);
			String key = templateKey(i, template);
			List<AbstractWidget> widgets = templateRowWidgets.get(key);
			if (widgets == null || widgets.isEmpty()) continue;
			int visualIndex = visualTemplateIndex(i, template);
			int targetY = templateRowTop(visualIndex);
			int rowY = (int)Math.round(animatedTemplateRowY(template, targetY));
			boolean dragging = template != null && template.name != null && template.name.equals(draggingTemplateName) && templateDragMoved;
			for (AbstractWidget widget : widgets) {
				if (widget == null) continue;
				int y = widget == renameBox
					? TemplateCardText.renameFieldTop(rowY + TITLE_Y, NAME_FIELD_H)
					: rowY + (ROW_H - 4 - widget.getHeight()) / 2;
				TemplateListUi.placeRowWidget(widget, y, rowsTop, rowsBottom, dragging);
				if (widget == renameBox) widget.active = WidgetVisibility.get(widget);
			}
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && UiDropdown.isAnyMenuOpen()) {
            UiDropdown.closeAnyMenu(); return true;
        }
        if (event != null && importModalOpen) {
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				closeImportModal();
			}
			return true;
		}
		if (event != null && editingTemplateName != null) {
			if ((event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)
				&& renameBox != null && WidgetVisibility.get(renameBox) && renameBox.isFocused()) {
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
			if (editingTemplateName == null) deleteSelected();
			return true;
		}
		return false;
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
		if (importModalOpen) {
			return true;
		}
		if (UiDropdown.handleGlobalScroll(mx, my, deltaY)) return true;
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
        if (UiDropdown.handleGlobalClick(e, doubleClick)) return true;
		if (importModalOpen) {
			return handleImportModalClick(e.x(), e.y(), e.button());
		}
		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && handleScrollbarClick(e.x(), e.y())) {
			return true;
		}
		if (e.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && renameBox != null && WidgetVisibility.get(renameBox) && editingTemplateName != null) {
			if (renameBox.isMouseOver(e.x(), e.y())) {
				return super.mouseClicked(e, doubleClick);
			}
			commitInlineRename();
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
		if (importModalOpen || UiDropdown.handleGlobalDrag(e)) {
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
        if (UiDropdown.handleGlobalRelease(event)) {
            clearTemplateDrag(); draggingScrollbar = false; setDragging(false); return true;
        }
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
		if (placement != null) {
			closeScreen();
			placement.accept(t);
			return;
		}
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

	private void beginInlineRename(WaypointTemplates.Template template) {
		if (template == null || template.name == null || template.name.isBlank()) {
			return;
		}
		clearTemplateDrag();
		editingTemplateName = template.name;
		renameBox = null;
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
			String savedName = WaypointTemplates.renameTemplate(oldName, value);
			templates = new ArrayList<>(WaypointTemplates.all());
			if (savedName != null) {
				selectTemplateByName(savedName);
				if (!savedName.equals(value)) showStatusToast("Renamed to " + savedName);
			}
		}
		this.init();
	}

	private void cancelInlineRename() {
		editingTemplateName = null;
		renameBox = null;
		this.init();
	}

	private void exportSelected() {
		WaypointTemplates.Template t = selected();
		if (t == null) return;
		TemplateLibraryImportExport.exportTemplate(this, t);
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
		importFeedback = null;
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
        var pointer = UiDropdownPointer.capture(mx, my);
        mx = pointer.backgroundX(); my = pointer.backgroundY();
		TemplateEditorRenderSupport.renderFrame(guiGraphics, this.font, this.title, screenScale, this.width, this.height, panelX, panelY, panelW, panelH, HEADER_H);

		if (statusToastText != null && !statusToastText.isBlank() && System.currentTimeMillis() <= statusToastUntilMs) {
			String status = UiRenderUtil.ellipsize(this.font, statusToastText, panelW - pad * 2 - 10);
			int w = this.font.width(status) + 10;
			int x = panelX + (panelW - w) / 2;
			int y = panelY + 26;
			guiGraphics.fill(x, y, x + w, y + 14, UiTheme.PANEL_HEADER_BG);
			guiGraphics.drawString(this.font, status, x + 5, y + 3, statusToastColor, false);
		}

		TemplateEditorRenderSupport.renderSubtitle(guiGraphics, this.font, panelX, panelY, HEADER_H, PAD);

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
				com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, rowX, y, rowW, rowH - 4, hovered ? UiTheme.CONTROL_BORDER_HOVER : 0x604F5964);

				if (t == null) continue;
				TemplateEditorRenderSupport.renderDragDots(guiGraphics, layout.dragX(), y + 26, 0xFF7F8994);
				int previewSize = layout.previewSize();
				int previewX = layout.previewX();
				int previewY = y + (rowH - 4 - previewSize) / 2;
				TemplatePreviewRenderer.renderPreviewBox(guiGraphics, t, previewX, previewY, previewSize);

				String name = t.name != null ? t.name : "Template";
				guiGraphics.drawString(this.font, UiRenderUtil.ellipsize(this.font, TemplatePreviewRenderer.summary(t), nameMaxW),
					layout.nameX(), y + SUMMARY_Y, UiTheme.TEXT_SUBTLE, false);
				if (nameMaxW > 0 && (editingTemplateName == null || !name.equals(editingTemplateName))) {
					guiGraphics.drawString(this.font, TemplateCardText.title(this.font, name, nameMaxW), layout.nameX(), y + TITLE_Y, UiTheme.TEXT, false);
				}
			}
			TemplateEditorRenderSupport.renderDragPreview(guiGraphics, this.font, templates, draggingTemplateName, templateDragMoved, templateDragTargetIdx, templateDragCurrentY, layout, templateRowTop(Math.max(0, templateDragTargetIdx)), templateRowTop(0), panelY + panelH - PAD - btnH - 30 - ROW_H, ROW_H, nameMaxW);
			guiGraphics.disableScissor();
			renderTemplateScrollbar(guiGraphics);
		}

		TemplateEditorRenderSupport.renderFooter(guiGraphics, this.font, statusToastText, statusToastUntilMs, panelX, panelY, panelW, panelH, PAD, btnH);

		updateTemplateRowWidgetPositions();
		super.render(guiGraphics, mx, my, delta);
		UiDropdown.renderGlobalMenu(guiGraphics, pointer.x(), pointer.y());
		if (importModalOpen) ImportDropModalUi.render(guiGraphics, this.font, panelX, panelY, panelW, panelH,
			importModalX(), importModalY(), importModalW(), importModalH(), importModalOpenedAtMs, mx, my,
			"Import Template", "Drag and drop your .wtemplate file here", importFeedback);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	private int rowsTop() {
		return panelY + HEADER_H + 42;
	}

	private int rowsBottom() {
		return panelY + panelH - PAD - btnH - 30;
	}





	private void renderTemplateScrollbar(GuiGraphics graphics) {
		TemplateEditorRenderSupport.renderScrollbar(graphics, templates.size(), visibleRows, templateScrollbarTrackX(), rowsTop(), templateScrollbarTrackH(), templateScrollbarThumb(), draggingScrollbar);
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
