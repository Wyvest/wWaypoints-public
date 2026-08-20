package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** State model and layout/scroll calculations for the preset library screen. */
abstract class PresetLibraryScreenState extends com.wwaypoints.client.compat.CompatScreen {
	PresetLibraryScreenState(Screen parent, boolean embeddedMode) {
		super(Component.literal("Presets"));
		this.parent = parent;
		this.embeddedMode = embeddedMode;
	}

	final MyPresetRowLayout myPresetRowLayout() {
		int rowX = listX + 8;
		int rowW = Math.max(1, listW - 16);
		int actionGap = 10;
		int deleteW = 28;
		int shareW = 28;
		int editW = 28;
		int copyW = 28;
		int visibilityW = 28;
		int keybindW = 132;
		int actionRight = rowX + rowW - 14;
		int deleteX = actionRight - deleteW;
		int editX = deleteX - actionGap - editW;
		int shareX = editX - actionGap - shareW;
		int copyX = shareX - actionGap - copyW;
		int visibilityX = copyX - actionGap - visibilityW;
		int keybindX = visibilityX - actionGap - keybindW;
		int previewSize = 60;
		int previewX = rowX + 44;
		int dragX = rowX + 18;
		int nameX = previewX + previewSize + 16;
		int nameRight = keybindX - 18;
		return new MyPresetRowLayout(
			rowX, rowW, dragX, previewX, previewSize, nameX, nameRight,
			keybindX, keybindW,
			visibilityX, visibilityW, copyX, copyW, editX, editW, shareX, shareW, deleteX, deleteW
		);
	}

	static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	static final int BASE_PANEL_W = 720;
	static final int BASE_PANEL_H = 520;
	static final int PAD = 12;
	static final int HEADER_H = 24;
	static final int ROW_H = 22;
	static final int MY_PRESET_ROW_H = 74;
	static final int BUTTON_H = 18;
	static final int MY_PRESET_FOOTER_BUTTON_H = 22;
	static final int NAME_FIELD_H = 20;
	static final int PRESET_EXPORT_FORMAT_VERSION = 1;
	static final ResourceLocation EYE_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/eye_icon.png");
	static final ResourceLocation EYE_CLOSED_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/eye_closed_icon.png");
	static final ResourceLocation SHARE_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/share.png");
	static final ResourceLocation IMPORT_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/import.png");
	static final ResourceLocation IMPORT_DROP_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/dragndrop.png");
	static final ResourceLocation FOLDER_OPEN_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/folder_open.png");
	static final ResourceLocation EDIT_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/pencil2.png");
	static final ResourceLocation COPY_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/copy.png");
	static final ResourceLocation DELETE_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/trash16.png");
	static final ResourceLocation GLOBAL_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/nav_global.png");
	static final ResourceLocation DATA_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/nav_data.png");
	static final ResourceLocation KEYBOARD_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/nav_controls.png");

	enum View {
		MY_PRESETS,
		CREATE_FROM
	}

	final Screen parent;
	final boolean embeddedMode;
	int embeddedX;
	int embeddedY;
	int embeddedW;
	int embeddedH;
	int modalViewportX;
	int modalViewportY;
	int modalViewportW;
	int modalViewportH;
	int panelX;
	int panelY;
	int panelW;
	int panelH;
	int listX;
	int listY;
	int listW;
	int listH;
	int contentTop;
	View activeView = View.MY_PRESETS;
	float screenScale = 1.0f;
	EditBox renameBox;
	EditBox createNameBox;
	EditBox duplicateNameBox;
	String editingPresetId;
	KeyMapping editingPresetKeyMapping;
	String draggingPresetId;
	int dragStartIndex = -1;
	int dragTargetIndex = -1;
	double dragStartY;
	double dragCurrentY;
	boolean dragMoved;
	double myPresetsScroll;
	final Map<String, Double> myPresetAnimatedRows = new HashMap<>();
	final Map<String, List<AbstractWidget>> myPresetRowWidgets = new HashMap<>();
	boolean draggingMyPresetScrollbar;
	double myPresetScrollbarGrabOffset;
	String lastMyPresetNameClickId;
	long lastMyPresetNameClickMs;
	LabelPreset deleteModalPreset;
	PresetDeleteConfirmScreen.AffectCounts deleteModalCounts = new PresetDeleteConfirmScreen.AffectCounts(0, 0);
	List<LabelPreset> deleteModalReplacements = List.of();
	LabelPreset deleteModalReplacement;
	boolean deleteModalShowImpact;
	boolean deleteModalDropdownOpen;
	long deleteModalOpenedAtMs;
	long deleteModalDropdownOpenedAtMs;
	long deleteModalDropdownClosedAtMs;
	double deleteModalDropdownScroll;
	boolean createModalOpen;
	long createModalOpenedAtMs;
	LabelPreset duplicateModalPreset;
	String duplicateNameDraft = "";
	String duplicateValidationError = "";
	long duplicateModalOpenedAtMs;
	boolean importModalOpen;
	long importModalOpenedAtMs;
	final PresetLibraryBlockPropertiesModal.State blockPropertiesModal = new PresetLibraryBlockPropertiesModal.State();
	int renderMouseX;
	int renderMouseY;
	BuiltInPresets.Definition selectedBuiltIn;
	String presetNameDraft = "";
	boolean presetNameUserModified;
	boolean suppressPresetNameResponder;
	String validationError = "";
	String statusMessage = "";
	int statusColor = UiTheme.TEXT_MUTED;
	long statusMessageUntilMs;
	final UiTooltips myPresetTooltips = new UiTooltips();
	final Waypoint createPreviewWaypoint = new Waypoint(
		"preset_create_preview", BlockPos.ZERO, "w", 0x4CAEFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL
	);
	static volatile Path lastNativeDialogDir;
	List<BuiltInPresets.Definition> builtInRows = List.of();
	List<LabelPreset> myRows = List.of();
	final long screenOpenAnimStartMs = System.currentTimeMillis();

	final void initLayout() {
		if (embeddedMode) {
			screenScale = 1.0f;
			this.width = embeddedW;
			this.height = embeddedH;
			panelX = embeddedX;
			panelY = embeddedY;
			panelW = embeddedW;
			panelH = embeddedH;
			if (modalViewportW <= 0 || modalViewportH <= 0) {
				modalViewportX = panelX;
				modalViewportY = panelY;
				modalViewportW = panelW;
				modalViewportH = panelH;
			}
		} else {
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

			panelW = Math.min(BASE_PANEL_W, Math.max(560, this.width - 56));
			panelH = Math.min(BASE_PANEL_H, Math.max(320, this.height - 56));
			panelX = (this.width - panelW) / 2;
			panelY = (this.height - panelH) / 2;
		}
		listX = panelX + PAD;
		listW = panelW - PAD * 2;
		contentTop = panelY + HEADER_H + PAD;
		listY = contentTop;
		listH = panelH - HEADER_H - PAD * 3 - BUTTON_H - 8;
	}

	int createNameFieldW() {
		return Math.min(410, Math.max(260, createModalW() - 144));
	}

	int createNameFieldX(int fieldW) {
		return createModalX() + 24;
	}

	int createNameFieldY() {
		return createModalY() + 78;
	}

	int createModalW() {
		int basisW = embeddedMode ? modalViewportW : panelW;
		return Math.min(620, basisW - 80);
	}

	int createModalH() {
		int basisH = embeddedMode ? modalViewportH : panelH;
		return Math.min(360, basisH - 88);
	}

	int createModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - createModalW()) / 2;
	}

	int createModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - createModalH()) / 2;
	}

	int createCardTop() {
		return createNameFieldY() + NAME_FIELD_H + 26;
	}

	int createDetailsY() {
		return createModalY() + createModalH() - 104;
	}

	int duplicateNameFieldW() {
		return Math.min(300, Math.max(180, duplicateModalW() - 92));
	}

	int duplicateNameFieldX(int fieldW) {
		return duplicateModalX() + 24;
	}

	int duplicateNameFieldY() {
		return duplicateModalY() + 76;
	}

	int duplicateModalW() {
		int basisW = embeddedMode ? modalViewportW : panelW;
		return Math.min(360, Math.max(280, basisW - 96));
	}

	int duplicateModalH() {
		int basisH = embeddedMode ? modalViewportH : panelH;
		return Math.min(176, Math.max(154, basisH - 96));
	}

	int duplicateModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - duplicateModalW()) / 2;
	}

	int duplicateModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - duplicateModalH()) / 2;
	}

	int importModalW() {
		int basisW = embeddedMode ? modalViewportW : panelW;
		return Math.min(300, Math.max(236, basisW - 96));
	}

	int importModalH() {
		int basisH = embeddedMode ? modalViewportH : panelH;
		return Math.min(248, Math.max(210, basisH - 96));
	}

	int importModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - importModalW()) / 2;
	}

	int importModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - importModalH()) / 2;
	}

	boolean hasActiveStatus() {
		return statusMessage != null && !statusMessage.isBlank() && System.currentTimeMillis() <= statusMessageUntilMs;
	}

	int myPresetFooterTextY() {
		return panelY + panelH - PAD - MY_PRESET_FOOTER_BUTTON_H - 15;
	}

	final BuiltInPresets.Definition builtInAt(double mouseX, double mouseY) {
		if (builtInRows.isEmpty()) return null;
		int count = builtInRows.size();
		int gap = 12;
		int cardTop = createCardTop();
		int detailsH = 58;
		int detailsY = createDetailsY();
		int availableW = createModalW() - 48;
		int cardW = Math.max(104, Math.min(132, (availableW - gap * (count - 1)) / count));
		int totalW = cardW * count + gap * (count - 1);
		int cardX = createModalX() + (createModalW() - totalW) / 2;
		int cardH = Math.max(110, Math.min(150, detailsY - cardTop - 26));
		for (int i = 0; i < builtInRows.size(); i++) {
			int x = cardX + i * (cardW + gap);
			if (mouseX >= x && mouseX <= x + cardW && mouseY >= cardTop && mouseY <= cardTop + cardH) {
				return builtInRows.get(i);
			}
		}
		return null;
	}

	final int myPresetNameIndexAt(double mouseX, double mouseY) {
		if (mouseY < myPresetRowsTop() || mouseY > myPresetRowsBottom()) return -1;
		MyPresetRowLayout layout = myPresetRowLayout();
		if (mouseX < layout.nameX() - 8 || mouseX > layout.nameRight() + 8) return -1;
		for (int i = 0; i < myRows.size(); i++) {
			LabelPreset preset = myRows.get(i);
			int visualIndex = visualMyPresetIndex(i, preset);
			int targetY = myPresetRowTop(visualIndex);
			int rowY = (int)Math.round(myPresetAnimatedRows.getOrDefault(preset != null && preset.id != null ? preset.id : "", (double)targetY));
			if (mouseY >= rowY && mouseY <= rowY + MY_PRESET_ROW_H - 4) {
				if (LabelPresetStore.isBlockOnlyPreset(preset)) {
					return -1;
				}
				return i;
			}
		}
		return -1;
	}

	final int myPresetDragHandleIndexAt(double mouseX, double mouseY) {
		if (mouseY < myPresetRowsTop() || mouseY > myPresetRowsBottom()) return -1;
		MyPresetRowLayout layout = myPresetRowLayout();
		int handleRight = layout.previewX() + layout.previewSize() + 8;
		if (mouseX < layout.rowX() || mouseX > handleRight) return -1;
		for (int i = 0; i < myRows.size(); i++) {
			LabelPreset preset = myRows.get(i);
			int visualIndex = visualMyPresetIndex(i, preset);
			int targetY = myPresetRowTop(visualIndex);
			int rowY = (int)Math.round(myPresetAnimatedRows.getOrDefault(preset != null && preset.id != null ? preset.id : "", (double)targetY));
			if (mouseY >= rowY && mouseY <= rowY + MY_PRESET_ROW_H - 4) {
				if (LabelPresetStore.isBlockOnlyPreset(preset)) {
					return -1;
				}
				return i;
			}
		}
		return -1;
	}

	int myPresetRowTop(int index) {
		return myPresetRowsTop() + index * MY_PRESET_ROW_H - (int)Math.round(myPresetsScroll);
	}

	int visualMyPresetIndex(int index, LabelPreset preset) {
		if (!dragMoved || draggingPresetId == null || dragStartIndex < 0 || dragTargetIndex < 0) {
			return index;
		}
		if (preset != null && draggingPresetId.equals(preset.id)) {
			return dragTargetIndex;
		}
		if (dragTargetIndex > dragStartIndex && index > dragStartIndex && index <= dragTargetIndex) {
			return index - 1;
		}
		if (dragTargetIndex < dragStartIndex && index >= dragTargetIndex && index < dragStartIndex) {
			return index + 1;
		}
		return index;
	}

	int myPresetRowsTop() {
		return panelY + HEADER_H + 42;
	}

	int myPresetRowsBottom() {
		return panelY + panelH - PAD - MY_PRESET_FOOTER_BUTTON_H - 30;
	}

	double myPresetMaxScroll() {
		int viewportH = Math.max(1, myPresetRowsBottom() - myPresetRowsTop());
		int contentH = Math.max(0, myRows.size() * MY_PRESET_ROW_H);
		return Math.max(0, contentH - viewportH);
	}

	double animatedMyPresetRowY(LabelPreset preset, int targetY) {
		if (preset == null || preset.id == null) {
			return targetY;
		}
		if (!UiAnimations.enabled()) {
			myPresetAnimatedRows.put(preset.id, (double)targetY);
			return targetY;
		}
		double current = myPresetAnimatedRows.getOrDefault(preset.id, (double)targetY);
		double alpha = 0.14;
		double next = current + ((double)targetY - current) * alpha;
		if (Math.abs(next - targetY) < 0.35) {
			next = targetY;
		}
		myPresetAnimatedRows.put(preset.id, next);
		return next;
	}

	void pruneMyPresetAnimations() {
		Set<String> ids = new HashSet<>();
		for (LabelPreset preset : myRows) {
			if (preset != null && preset.id != null) ids.add(preset.id);
		}
		myPresetAnimatedRows.keySet().removeIf(id -> !ids.contains(id));
	}

	void renderMyPresetScrollbar(GuiGraphics g, int rowsTop, int rowsBottom) {
		double maxScroll = myPresetMaxScroll();
		if (maxScroll <= 0.5) return;
		int trackX = myPresetScrollbarTrackX();
		int trackY = rowsTop;
		int trackH = myPresetScrollbarTrackH();
		int thumbH = myPresetScrollbarThumbH();
		int thumbY = myPresetScrollbarThumbY();
		g.fill(trackX, trackY, trackX + 4, trackY + trackH, 0x301D232A);
		g.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, draggingMyPresetScrollbar ? 0xFFE5EDF7 : 0xAA7A8490);
	}

	int myPresetScrollbarTrackX() {
		return panelX + panelW - PAD - 6;
	}

	int myPresetScrollbarTrackH() {
		return Math.max(24, myPresetRowsBottom() - myPresetRowsTop());
	}

	int myPresetScrollbarThumbH() {
		int trackH = myPresetScrollbarTrackH();
		int contentH = Math.max(1, myRows.size() * MY_PRESET_ROW_H);
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(0, trackH, trackH, contentH, myPresetsScroll, 24);
		return thumb != null ? thumb.height() : trackH;
	}

	int myPresetScrollbarThumbY() {
		int trackY = myPresetRowsTop();
		int trackH = myPresetScrollbarTrackH();
		int contentH = Math.max(1, myRows.size() * MY_PRESET_ROW_H);
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackY, trackH, trackH, contentH, myPresetsScroll, 24);
		return thumb != null ? thumb.y() : trackY;
	}

	final void scrollMyPresetsToThumb(double thumbY) {
		double maxScroll = myPresetMaxScroll();
		if (maxScroll <= 0.5) return;
		int trackY = myPresetRowsTop();
		int trackH = myPresetScrollbarTrackH();
		int thumbH = myPresetScrollbarThumbH();
		myPresetsScroll = UiListViewport.scrollForScrollbarThumb(thumbY, trackY, trackH, thumbH, maxScroll);
	}

	final void updateMyPresetRowWidgetPositions() {
		if (activeView != View.MY_PRESETS || myPresetRowWidgets.isEmpty()) return;
		int rowsTop = myPresetRowsTop();
		int rowsBottom = myPresetRowsBottom();
		for (int i = 0; i < myRows.size(); i++) {
			LabelPreset preset = myRows.get(i);
			if (preset == null || preset.id == null) continue;
			List<AbstractWidget> widgets = myPresetRowWidgets.get(preset.id);
			if (widgets == null || widgets.isEmpty()) continue;
			boolean dragging = preset.id.equals(draggingPresetId) && dragMoved;
			int visualIndex = visualMyPresetIndex(i, preset);
			int targetY = myPresetRowTop(visualIndex);
			int rowY = (int)Math.round(animatedMyPresetRowY(preset, targetY));
			boolean intersectsViewport = !dragging && rowY + MY_PRESET_ROW_H - 4 > rowsTop && rowY < rowsBottom;
			for (AbstractWidget widget : widgets) {
				if (widget == null) continue;
				widget.visible = intersectsViewport;
				if (!intersectsViewport) continue;
				widget.setY(rowY + (MY_PRESET_ROW_H - widget.getHeight()) / 2);
				if (widget instanceof PresetActionButton actionButton) {
					actionButton.setVerticalClip(rowsTop, rowsBottom);
				} else if (widget instanceof UiTextureButton textureButton) {
					textureButton.setVerticalClip(rowsTop, rowsBottom);
				}
			}
		}
	}

	void renderMyPresetDragPreview(GuiGraphics g, int mouseY, int nameW) {
		if (draggingPresetId == null || !dragMoved) return;
		MyPresetRowLayout layout = myPresetRowLayout();
		int rowX = layout.rowX();
		int rowW = layout.rowW();
		int targetY = myPresetRowTop(Math.max(0, dragTargetIndex));
		g.fill(rowX + 4, targetY - 2, rowX + rowW - 4, targetY + 1, UiTheme.ACCENT);
		LabelPreset dragging = null;
		for (LabelPreset preset : myRows) {
			if (preset != null && draggingPresetId.equals(preset.id)) {
				dragging = preset;
				break;
			}
		}
		if (dragging == null) return;
		int y = (int)Math.round(dragCurrentY - MY_PRESET_ROW_H / 2.0);
		y = Math.max(myPresetRowTop(0), Math.min(panelY + panelH - PAD - BUTTON_H - 30 - MY_PRESET_ROW_H, y));
		g.fill(rowX, y, rowX + rowW, y + MY_PRESET_ROW_H - 4, UiTheme.ROW_SELECTED_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, rowX, y, rowW, MY_PRESET_ROW_H - 4, UiTheme.ACCENT);
		String label = LabelPresetStore.displayNameWithState(dragging);
		if (this.font.width(label) > nameW) {
			label = this.font.plainSubstrByWidth(label, nameW - this.font.width("...")) + "...";
		}
		if (nameW > 0) {
			g.drawString(this.font, Component.literal(label), layout.nameX(), y + (MY_PRESET_ROW_H - this.font.lineHeight) / 2 - 1, UiTheme.TEXT, false);
		}
	}

	void closeDeleteModalDropdown() {
		if (!deleteModalDropdownOpen) return;
		deleteModalDropdownOpen = false;
		deleteModalDropdownClosedAtMs = System.currentTimeMillis();
	}

	int deleteModalW() {
		return Math.min(356, panelW - 96);
	}

	int deleteModalH() {
		return deleteModalShowImpact ? 292 : 152;
	}

	int deleteModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - deleteModalW()) / 2;
	}

	int deleteModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - deleteModalH()) / 2;
	}

	final int maxReorderableMyPresetIndex() {
		int last = Math.max(0, myRows.size() - 1);
		for (int i = 0; i < myRows.size(); i++) {
			if (LabelPresetStore.isBlockOnlyPreset(myRows.get(i))) {
				return Math.max(0, i - 1);
			}
		}
		return last;
	}

	final boolean autoScrollMyPresetsDuringDrag(double y) {
		double maxScroll = myPresetMaxScroll();
		if (!dragMoved || maxScroll <= 0.5) return false;
		int top = myPresetRowsTop();
		int bottom = myPresetRowsBottom();
		int edge = 38;
		double delta = 0.0;
		if (y < top + edge) {
			delta = -Math.max(4.0, (top + edge - y) * 0.32);
		} else if (y > bottom - edge) {
			delta = Math.max(4.0, (y - (bottom - edge)) * 0.32);
		}
		if (Math.abs(delta) < 0.01) return false;
		double before = myPresetsScroll;
		myPresetsScroll = UiListViewport.clampPixelScroll(myPresetsScroll + delta, maxScroll);
		return Math.abs(myPresetsScroll - before) > 0.01;
	}

}
